(ns aialae.state
  "What happens when someone does something. `handle` is pure: it takes the
  state and an event and returns the next state plus a list of effects for
  `aialae.app` to carry out.

  State is {:entries {calc-id entry} :past {calc-id [entry ...]} :notice text
  :walk the walkthrough at /deals/}."
  (:require [aialae.catalog :as catalog]
            [aialae.codec :as codec]
            [aialae.deals.views :as deals]
            [aialae.engine :as engine]
            [aialae.format :as fmt]
            [clojure.string :as str]))

(def initial
  {:entries (update-vals catalog/by-id engine/default-entry)
   :past {}
   :walk deals/initial})

(def ^:private undo-depth 50)

(defn- change [state calc-id f]
  (let [before (get-in state [:entries calc-id])
        after  (f before)]
    (if (= before after)
      state
      (-> state
          (assoc-in [:entries calc-id] after)
          (update-in [:past calc-id] #(vec (take-last undo-depth (conj (or % []) before))))
          (dissoc :notice)))))

(defn- without [v i] (into (subvec v 0 i) (subvec v (inc i))))

(defn summary
  "The result as plain text, to paste in an email."
  [calc entry]
  (let [{:keys [env]} (engine/run calc entry)
        names (engine/labels calc)
        line  (fn [id] (str (:label (names id)) ": " (fmt/number (:unit (names id)) (env id))))
        say   (engine/conclusion calc env)]
    (str/join
     "\n"
     (concat [(:calc/title calc) ""]
             (when say [(apply str (map #(if (symbol? %) (fmt/number (:unit (names %)) (env %)) %) say)) ""])
             ["Entered"]
             (map (comp line :id) (:calc/inputs calc))
             (for [{:keys [id columns]} (:calc/tables calc)
                   row (get-in entry [:tables id])]
               (str/join ", " (for [{:keys [id label unit]} columns]
                                (if unit
                                  (str label " " (fmt/number unit (fmt/parse unit (row id))))
                                  (row id)))))
             ["" "Result"]
             (for [{:keys [id]} (:calc/formulas calc) :when (nil? (namespace id))] (line id))
             ["" "From AIALAE.com. An estimate from the numbers entered, not legal or actuarial advice."]))))

(defn handle
  "-> {:state next :effects [[effect & args] ...]}"
  [state [event calc-id & args]]
  (let [calc (catalog/by-id calc-id)
        edit (fn [f] {:state (change state calc-id f)})
        walk (fn [f & args]
               (let [next (apply update state :walk f args)]
                 {:state next :effects (when (not= (get-in state [:walk :step]) (get-in next [:walk :step]))
                                         [[:show-step (name (get-in next [:walk :step]))]])}))]
    (case event
      :input/set    (let [[id text] args] (edit #(assoc-in % [:inputs id] text)))
      :cell/set     (let [[table i id text] args] (edit #(assoc-in % [:tables table i id] text)))
      :row/add      (let [[table] args
                          spec (some #(when (= table (:id %)) %) (:calc/tables calc))]
                      (edit #(update-in % [:tables table] conj (engine/blank-row spec))))
      :row/remove   (let [[table i] args] (edit #(update-in % [:tables table] without i)))
      :preset/apply (let [[i] args] (edit (constantly (engine/default-entry calc (get-in calc [:calc/presets i])))))
      :entry/reset  (edit (constantly (engine/default-entry calc)))
      :entry/undo   {:state (if-let [before (peek (get-in state [:past calc-id]))]
                              (-> state
                                  (assoc-in [:entries calc-id] before)
                                  (update-in [:past calc-id] pop)
                                  (dissoc :notice))
                              state)}
      :link/copy    {:state state
                     :effects [[:copy-link (codec/encode calc (get-in state [:entries calc-id]))]]}
      :summary/copy {:state state
                     :effects [[:copy-text (summary calc (get-in state [:entries calc-id]))]]}
      :link/open    {:state (assoc-in state [:entries calc-id] (codec/decode calc (first args)))}
      :walk/go      (walk deals/go calc-id)
      :walk/move    (walk deals/move calc-id)
      :walk/set     (walk deals/set-value calc-id (first args))
      :walk/toggle  (walk deals/toggle calc-id)
      :walk/reset   {:state (assoc state :walk (deals/go deals/initial (get-in state [:walk :step])))}
      :form/ignore  {:state state}
      :notice/show  {:state (assoc state :notice (first args))})))
