(ns aialae.engine
  "Runs a calculator. A calculator is data (see `aialae.schema/Calculator`), an
  entry is what someone typed into it, and `run` turns the two into numbers.

  An entry is {:inputs {symbol text} :tables {symbol [{symbol text}]}}. It keeps
  raw text so a half-typed number is never rewritten under the cursor."
  (:require [aialae.expr :as expr]
            [aialae.format :as fmt]))

(defn default-entry
  "The entry a calculator opens with, or opens with after choosing `preset`."
  ([calc] (default-entry calc nil))
  ([{:calc/keys [inputs tables]} preset]
   (let [as-text (fn [unit x] (if (number? x) (fmt/field unit x) x))]
     {:inputs (into {} (for [{:keys [id unit default]} inputs]
                         [id (as-text unit (get-in preset [:inputs id] default))]))
      :tables (into {} (for [{:keys [id columns rows]} tables]
                         [id (mapv (fn [row]
                                     (into {} (map (fn [{:keys [id unit]} cell]
                                                     [id (as-text unit cell)])
                                                   columns row)))
                                   (get-in preset [:tables id] rows))]))})))

(defn blank-row [{:keys [columns]}]
  (into {} (for [{:keys [id unit]} columns] [id (if unit "0" "")])))

;; --- Reading what was typed -------------------------------------------------

(defn- read-number [{:keys [unit min max]} raw]
  (let [n (fmt/parse unit raw)]
    (cond
      (nil? n)              {:error "Enter a number"}
      (and min (< n min))   {:error (str "Use " (fmt/number unit min) " or more")}
      (and max (> n max))   {:error (str "Use " (fmt/number unit max) " or less")}
      :else                 {:value n})))

(defn- column-spec [column]
  (merge {:min 0} (when (= :percent (:unit column)) {:max 1}) column))

(defn- read-entry
  "-> {:env {symbol value} :errors {path message}}. A cell's path is
  [table row column] and an input's path is [input]."
  [{:calc/keys [inputs tables]} entry]
  (let [cells (concat
               (for [{:keys [id] :as spec} inputs]
                 [[id] (read-number spec (get-in entry [:inputs id]))])
               (for [{table :id :keys [columns]} tables
                     [i row] (map-indexed vector (get-in entry [:tables table]))
                     {:keys [id unit] :as column} columns
                     :when unit]
                 [[table i id] (read-number (column-spec column) (get row id))]))
        value (into {} (map (fn [[path r]] [path (:value r)])) cells)]
    {:errors (into {} (keep (fn [[path r]] (when (:error r) [path (:error r)]))) cells)
     :env (into {}
                (concat
                 (for [{:keys [id]} inputs] [id (value [id])])
                 (for [{table :id :keys [columns]} tables
                       {:keys [id unit]} columns
                       :when unit]
                   [id (mapv #(value [table % id])
                             (range (count (get-in entry [:tables table]))))])))}))

;; --- Running formulas -------------------------------------------------------

(defn formula-order
  "Formulas sorted so each one comes after everything it reads. Throws ex-info
  if they go in a circle."
  [formulas]
  (let [by-id (into {} (map (juxt :id identity)) formulas)
        visit (fn visit [{:keys [done path] :as acc} id]
                (cond
                  (done id) acc
                  (some #{id} path)
                  (throw (ex-info (str "Formulas go in a circle at " id)
                                  {:type :aialae/circular-formula :path (conj path id)}))
                  :else
                  (-> (reduce visit (update acc :path conj id)
                              (filter by-id (sort-by str (expr/references (:expr (by-id id))))))
                      (assoc :path path)
                      (update :done conj id)
                      (update :order conj (by-id id)))))]
    (:order (reduce visit {:done #{} :path [] :order []} (map :id formulas)))))

(defn- fill-column
  "A row formula that comes out the same for every row, such as an equal share,
  is one value until it is spread over its table."
  [env id value]
  (if-let [table (and (not (vector? value)) (expr/table-of id))]
    (let [column (some (fn [[k v]] (when (and (vector? v) (= table (expr/table-of k))) v)) env)]
      (vec (repeat (count column) value)))
    value))

(defn- run-formulas [formulas env]
  (reduce (fn [env {:keys [id expr]}]
            (assoc env id (fill-column env id (expr/evaluate env expr))))
          env
          (formula-order formulas)))

(defn run
  "-> {:env {symbol value} :errors {path message}}"
  [calc entry]
  (update (read-entry calc entry) :env #(run-formulas (:calc/formulas calc) %)))

(defn conclusion
  "The first sentence whose `:when` holds, as [text-or-symbol ...], or nil when
  the numbers it needs are missing."
  [{:calc/keys [conclusions]} env]
  (some (fn [{:keys [say] test :when}]
          (when (and (or (nil? test) (expr/evaluate env test))
                     (every? #(some? (env %)) (filter symbol? say)))
            say))
        conclusions))

(defn sensitivity
  "How far `:calc/watch` moves when each input alone goes 20% down or up, held
  to the input's own limits. Biggest mover first."
  [{:calc/keys [inputs formulas watch]} env]
  (when (some? (env watch))
    (let [given  (apply dissoc env (map :id formulas))
          answer (fn [id v] (get (run-formulas formulas (assoc given id v)) watch))]
      (->> (for [{:keys [id label] lo :min hi :max} inputs
                 :let [v    (env id)
                       hold #(cond-> % lo (max lo) hi (min hi))
                       down (some->> v (* 0.8) hold (answer id))
                       up   (some->> v (* 1.2) hold (answer id))]
                 :when (and down up (not= down up))]
             {:id id :label label :down down :up up :swing (abs (- up down))})
           (sort-by (juxt (comp - :swing) (comp str :id)))
           vec))))

(defn labels
  "symbol -> {:label :unit} for everything in a calculator."
  [{:calc/keys [inputs tables formulas]}]
  (into {} (map (juxt :id #(select-keys % [:label :unit])))
        (concat inputs (mapcat :columns tables) formulas)))
