(ns aialae.schema
  "The shape of everything on the site that is data. Read this first.

  Only tests and the site build load this namespace, so Malli never reaches a
  visitor's browser. `problems` goes past shape: it checks that every formula's
  units work out and that every name a calculator uses exists."
  (:require [aialae.engine :as engine]
            [aialae.expr :as expr]
            [aialae.jurisdiction :as jurisdiction]
            [aialae.mso :as mso]
            [malli.core :as m]
            [malli.error :as me]))

(def Line [:enum :wc :gl :cd])
(def Unit (into [:enum] (keys expr/units)))
(def Label [:string {:min 1 :max 80}])
(def Prose [:string {:min 1}])

(def Expr
  [:schema
   {:registry
    {::expr [:or number? symbol?
             [:and seq?
              [:cat (into [:enum] expr/operators) [:+ [:schema [:ref ::expr]]]]]]}}
   [:ref ::expr]])

(def Input
  [:map {:closed true}
   [:id simple-symbol?]
   [:label Label]
   [:unit Unit]
   [:default number?]
   [:min {:optional true} number?]
   [:max {:optional true} number?]
   [:hint {:optional true} Prose]])

(def Column
  "A column with no unit holds text."
  [:map {:closed true} [:id qualified-symbol?] [:label Label] [:unit {:optional true} Unit]])

(def Row [:vector [:or number? :string]])

(def Table
  [:map {:closed true}
   [:id simple-symbol?] [:label Label] [:add-label Label]
   [:columns [:vector {:min 2} Column]]
   [:rows [:vector {:min 1} Row]]])

(def Formula
  [:map {:closed true} [:id symbol?] [:label Label] [:unit Unit] [:expr Expr]])

(def Conclusion
  [:map {:closed true} [:when {:optional true} Expr] [:say [:vector {:min 1} [:or :string symbol?]]]])

(def BarGroup
  [:map {:closed true}
   [:label Label]
   [:bars [:vector {:min 1}
           [:map {:closed true} [:label Label] [:id simple-symbol?] [:tone [:enum :payer :firm :total]]]]]])

(def Preset
  [:map {:closed true}
   [:label Label]
   [:inputs {:optional true} [:map-of simple-symbol? number?]]
   [:tables {:optional true} [:map-of simple-symbol? [:vector Row]]]])

(def Calculator
  [:map {:closed true}
   [:calc/id simple-keyword?]
   [:calc/title Label]
   [:calc/question Prose]
   [:calc/lines [:set {:min 1} Line]]
   [:calc/intro Prose]
   [:calc/inputs [:vector Input]]
   [:calc/tables {:optional true} [:vector Table]]
   [:calc/formulas [:vector {:min 1} Formula]]
   [:calc/conclusions [:vector {:min 1} Conclusion]]
   [:calc/figures [:vector {:min 1 :max 3} simple-symbol?]]
   [:calc/row-results {:optional true} [:map-of simple-symbol? [:vector qualified-symbol?]]]
   [:calc/bars-title {:optional true} Label]
   [:calc/bars {:optional true} [:vector BarGroup]]
   [:calc/watch simple-symbol?]
   [:calc/presets [:vector Preset]]
   [:calc/starting {:optional true} Prose]
   [:calc/cautions [:vector {:min 1} Prose]]])

(def State (into [:enum] (sort (keys jurisdiction/state-names))))

(def Checked
  [:map {:closed true}
   [:checked [:re #"^\d{4}-\d{2}-\d{2}$"]]
   [:states [:map-of State Prose]]])

(def Url [:re #"^https://[^\s]+$"])

(def Rule
  "One thing outside the site that changes what AI does to ALAE. `:read` says
  whether we read the source itself or only reports about it.
  `:status` marks what isn't in force, so the page never calls it a law."
  [:map {:closed true}
   [:rule/id simple-keyword?]
   [:rule/state State]
   [:rule/status {:optional true} [:enum :proposed :died]]
   [:rule/title Label]
   [:rule/kind [:enum :law :ethics :carrier :court :standard :data]]
   [:rule/where Label]
   [:rule/when Label]
   [:rule/says Prose]
   [:rule/so-what Prose]
   [:rule/source [:map {:closed true} [:label Label] [:url Url]]]
   [:rule/read [:enum :primary :reported]]
   [:rule/checked [:re #"^\d{4}-\d{2}-\d{2}$"]]
   [:rule/review [:enum :draft :attorney-reviewed]]])

(def MsoEvent
  "One dated piece of news. `:from` is who says so and `:read` is whether we
  read it ourselves."
  [:map {:closed true}
   [:event/date [:re #"^\d{4}-\d{2}(-\d{2})?$"]]
   [:event/stage (into [:enum] mso/stages)]
   [:event/from [:enum :filing :announcement :on-record :unnamed-sources :adviser]]
   [:event/says Prose]
   [:event/source [:map {:closed true} [:label Label] [:url Url]]]
   [:event/read [:enum :primary :reported]]])

(def Mso
  "A company serving several defense firms (`:platform`), or one defense firm
  setting up its own (`:firm`). Its stage isn't stored: `aialae.mso/stage`."
  [:map {:closed true}
   [:mso/id simple-keyword?]
   [:mso/name Label]
   [:mso/kind [:enum :platform :firm]]
   [:mso/investor Label]
   [:mso/size Label]
   [:mso/about Prose]
   [:mso/unknown Prose]
   [:mso/events [:vector {:min 1} MsoEvent]]])

(def Msos
  [:map {:closed true}
   [:checked [:re #"^\d{4}-\d{2}-\d{2}$"]]
   [:entries [:vector {:min 1} Mso]]])

;; --- Checks a shape can't express -------------------------------------------

(defn- type-of [{:keys [id unit]}]
  {:dims (expr/units unit) :table (expr/table-of id)})

(defn- formula-problem [types {:keys [id expr] :as formula}]
  (try
    (let [{:keys [dims table]} (expr/infer types expr)
          want (type-of formula)]
      (cond
        (not (#{(:dims want) :any} dims))   {:formula id :problem :wrong-unit :got dims :want (:dims want)}
        (not (or (nil? table) (= table (:table want))))
        {:formula id :problem :wrong-table :got table :want (:table want)}))
    (catch #?(:clj Exception :cljs :default) e
      {:formula id :problem (:type (ex-data e)) :at (:expr (ex-data e))})))

(defn- reference-problems [{:calc/keys [inputs tables formulas figures row-results bars watch conclusions presets]}]
  (let [scalars (into #{} (map :id) (concat inputs (remove (comp expr/table-of :id) formulas)))
        columns (into #{} (map :id) (concat (mapcat :columns tables) (filter (comp expr/table-of :id) formulas)))
        used    (concat figures [watch]
                        (mapcat #(map :id (:bars %)) bars)
                        (mapcat #(filter symbol? (:say %)) conclusions))
        widths  (into {} (map (juxt :id (comp count :columns))) tables)
        rows    (concat (map (juxt :id :rows) tables) (mapcat :tables presets))]
    (concat
     (for [id used :when (not (scalars id))] {:problem :unknown-value :id id})
     (for [id (mapcat val row-results) :when (not (columns id))] {:problem :unknown-column :id id})
     (for [id (mapcat (comp keys :inputs) presets)
           :when (not (some #{id} (map :id inputs)))] {:problem :unknown-input :id id})
     (for [[id rs] rows, r rs :when (not= (count r) (widths id))] {:problem :row-width :table id :row r}))))

(defn problems
  "Everything wrong with a calculator, or nil."
  [calc]
  (if-let [e (m/explain Calculator calc)]
    [{:problem :shape :detail (me/humanize e)}]
    (let [{:calc/keys [inputs tables formulas conclusions]} calc
          everything (concat inputs (filter :unit (mapcat :columns tables)) formulas)
          types      (into {} (map (juxt :id type-of)) everything)]
      (seq (concat
            (for [[id n] (frequencies (map :id everything)) :when (> n 1)] {:problem :duplicate :id id})
            (keep #(formula-problem types %) formulas)
            (for [{test :when} conclusions
                  :when test
                  :let [t (try (:dims (expr/infer types test)) (catch #?(:clj Exception :cljs :default) e (ex-message e)))]
                  :when (not= :truth t)] {:problem :not-a-test :at test :got t})
            (reference-problems calc)
            (try (engine/formula-order formulas) nil
                 (catch #?(:clj Exception :cljs :default) e
                   [{:problem (:type (ex-data e)) :path (:path (ex-data e))}])))))))
