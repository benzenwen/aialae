(ns aialae.state
  "What happens when someone does something. `handle` is pure: it takes the
  state and an event and returns the next state plus a list of effects for
  `aialae.app` to carry out.

  State is {:entries {calc-id entry} :past {calc-id [entry ...]} :notice text
            :zoom {:at :motion :size}}. See `aialae.zoom` for the last one."
  (:require [aialae.catalog :as catalog]
            [aialae.codec :as codec]
            [aialae.engine :as engine]
            [aialae.format :as fmt]
            [aialae.zoom :as zoom]
            [clojure.string :as str]))

(def initial
  {:entries (update-vals catalog/by-id engine/default-entry)
   :past {}
   :zoom zoom/initial})

(def ^:private undo-depth 50)

(defn- change [state calc-id f]
  (let [before (get-in state [:entries calc-id])
        after  (f before)]
    (if (= before after)
      state
      (-> state
          (assoc-in [:entries calc-id] after)
          (update-in [:past calc-id] #(vec (take-last undo-depth (conj (or % []) before))))
          (dissoc :notice)
          (cond-> (= :zoom calc-id) (update :zoom zoom/show-case))))))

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
        edit (fn [f] {:state (change state calc-id f)})]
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
      :form/ignore  {:state state}
      :notice/show  {:state (assoc state :notice (first args))}
      (:zoom/go :zoom/step :zoom/play :zoom/scrub :zoom/size :zoom/tick)
      {:state (update state :zoom zoom/handle event (first args))})))
