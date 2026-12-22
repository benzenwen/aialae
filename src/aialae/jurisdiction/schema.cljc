(ns aialae.jurisdiction.schema
  "The shape of the state data. Read this before the files it describes.
  Only tests load it, so Malli never reaches a visitor's browser."
  (:require [aialae.schema :as schema]
            [malli.core :as m]
            [malli.error :as me]))

(def State [:enum "US" "FL" "CA" "TX" "NY" "IL" "PA" "NV" "AZ" "CO"])
(def Share [:double {:min 0.0 :max 2.0}])
(def Source [:map {:closed true} [:label schema/Prose] [:url schema/Url]])
(def Date [:re #"^\d{4}-\d{2}-\d{2}$"])
(def Read [:enum :primary :reported])

(def NaicLine [:enum :gl :cmp :wc])

(def Naic
  [:map {:closed true}
   [:year :int]
   [:source Source]
   [:disclaimer schema/Prose]
   [:adjusting-source Source]
   [:adjusting [:map-of NaicLine [:map {:closed true} [:adjusting-k pos-int?] [:losses-k pos-int?]]]]
   [:checks [:vector {:min 1} [:map {:closed true} [:state State] [:line NaicLine] [:dcc Share]]]]
   [:check-sources [:vector {:min 1} Source]]
   [:rows [:vector {:min 1}
           [:map {:closed true}
            [:state State] [:line NaicLine] [:premium-k pos-int?]
            [:losses Share] [:lae Share] [:page pos-int?]]]]])

(def Figure
  [:multi {:dispatch :figure/unit}
   [:percent [:ref ::percent]]
   [:usd [:ref ::usd]]])

(def ^:private figure-fields
  [[:figure/id simple-keyword?]
   [:figure/state State]
   [:figure/line [:enum :wc :gl :cd :cmp-liability]]
   [:figure/period schema/Label]
   [:figure/definition [:enum :alae :dcc :alae-counsel-and-other :attorney-fees]]
   [:figure/how [:enum :published :worked-out]]
   [:figure/caution schema/Prose]
   [:figure/source Source]
   [:figure/read Read]
   [:figure/checked Date]])

(def registry
  (merge (m/default-schemas)
         {::percent (into [:map {:closed true}
                           [:figure/unit [:= :percent]]
                           [:figure/value Share]
                           [:figure/measure [:enum :expense-to-loss :expense-to-payment]]]
                          figure-fields)
          ::usd     (into [:map {:closed true}
                           [:figure/unit [:= :usd]]
                           [:figure/value pos-int?]
                           [:figure/measure [:enum :defense-fees-paid :claimant-fees-approved
                                             :defense-fees-per-petition :expense-per-claim]]]
                          figure-fields)}))

(def Law
  [:map {:closed true}
   [:law/id simple-keyword?]
   [:law/state State]
   [:law/lines [:set {:min 1} schema/Line]]
   [:law/topic [:enum :what-counts :defense-in-limits :recoupment :contract-indemnity
                :who-pays-the-defense :who-pays-the-other-side
                :before-suit :settling :fault :deadline]]
   [:law/title schema/Label]
   [:law/when schema/Label]
   [:law/says schema/Prose]
   [:law/so-what schema/Prose]
   [:law/source Source]
   [:law/read Read]
   [:law/checked Date]
   [:law/review [:enum :draft :attorney-reviewed]]])

(defn- repeated [id-key xs]
  (for [[id n] (frequencies (map id-key xs)) :when (> n 1)] {:problem :duplicate :id id}))

(defn- misshapen [schema id-key xs]
  (for [x xs
        :let [e (m/explain schema x {:registry registry})]
        :when e]
    {:problem :shape :id (id-key x) :detail (me/humanize e)}))

(defn problems
  "Everything wrong with the state data, or nil."
  [{:keys [naic figures laws]}]
  (seq (concat (misshapen Naic :year [naic])
               (misshapen Figure :figure/id figures)
               (misshapen Law :law/id laws)
               (repeated (juxt :state :line) (:rows naic))
               (repeated :figure/id figures)
               (repeated :law/id laws))))
