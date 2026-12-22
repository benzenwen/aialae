(ns aialae.zoom.schema
  "The shape of resources/zoom/levels.edn, and the checks a shape can't express.
  Only tests and the site build load it, so Malli never reaches a browser."
  (:require [aialae.expr :as expr]
            [aialae.jurisdiction :as jurisdiction]
            [aialae.schema :as schema]
            [aialae.zoom :as zoom]
            [malli.core :as m]
            [malli.error :as me]))

(def Fact
  [:map {:closed true}
   [:id simple-symbol?] [:label schema/Label] [:unit schema/Unit] [:value pos?]
   [:source simple-keyword?] [:page {:optional true} pos-int?]])

(def Part
  [:map {:closed true} [:label schema/Label] [:amount schema/Expr] [:tone {:optional true} [:enum :risk]]])

(def Level
  [:map {:closed true}
   [:level/id simple-keyword?]
   [:level/name schema/Label]
   [:level/basis [:enum :published :estimate :example :case]]
   [:level/amount schema/Expr]
   [:level/parts [:or [:enum :case-lines :hour-lines] [:vector Part]]]
   [:level/rest {:optional true} schema/Label]
   [:level/inflow {:optional true} schema/Label]
   [:level/money schema/Prose]
   [:level/note {:optional true} schema/Prose]
   [:level/holder schema/Prose]
   [:level/risk schema/Prose]
   [:level/defense {:optional true} schema/Expr]
   [:level/defense-in {:optional true} schema/Prose]
   [:level/sources [:vector simple-keyword?]]])

(def Data
  [:map {:closed true}
   [:facts [:vector Fact]]
   [:examples [:vector (into [:map {:closed true}] (remove #(#{:source :page} (first %)) (drop 2 Fact)))]]
   [:sources [:map-of simple-keyword?
              [:map {:closed true} [:label schema/Prose] [:url schema/Url] [:read [:enum :primary :reported]]]]]
   [:levels [:vector {:min 2} Level]]])

(defn- types
  "Units of every name a level may use."
  [data]
  (let [{:calc/keys [inputs tables formulas]} zoom/calc
        dims (fn [xs] (into {} (for [{:keys [id unit]} xs :when unit] [id {:dims (expr/units unit) :table (expr/table-of id)}])))]
    (merge (into {} (map (fn [id] [id {:dims {:usd 1} :table nil}])) (keys (zoom/state-facts jurisdiction/naic)))
           '{fl-losses {:dims {} :table nil} one-hour {:dims {:hour 1} :table nil}}
           (dims (concat inputs (mapcat :columns tables) formulas (:facts data) (:examples data))))))

(defn problems
  ([] (problems zoom/data))
  ([data]
   (if-let [e (m/explain Data data)]
     [{:problem :shape :detail (me/humanize e)}]
     (let [types (types data)]
       (seq
        (concat
         (for [{:level/keys [id amount defense parts]} (:levels data)
               x (concat [amount] (when defense [defense]) (when (vector? parts) (map :amount parts)))
               :let [t (try (expr/infer types x) (catch #?(:clj Exception :cljs :default) e {:dims (ex-message e)}))]
               :when (not= {:dims {:usd 1} :table nil} t)]
           {:problem :not-dollars :level id :at x :got (:dims t)})
         (for [k (concat (map :source (:facts data)) (mapcat :level/sources (:levels data)))
               :when (not (get-in data [:sources k]))]
           {:problem :unknown-source :source k})
         (for [{:level/keys [id basis sources]} (:levels data)
               :when (and (#{:published :estimate} basis) (empty? sources))]
           {:problem :no-source :level id})))))))
