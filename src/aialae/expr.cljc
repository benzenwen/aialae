(ns aialae.expr
  "The formula language calculators are written in.

  A formula is plain EDN: a number, a symbol, or a list `(op arg ...)`. A symbol
  names either a single value (`hours`) or a table column (`tasks/hours`, where
  `tasks` is the table). Arithmetic on a column happens row by row, and
  `sum`, `largest` and `rows` turn a column into a single value.

  Three readings of the same formula live here: `evaluate` gives its value,
  `infer` gives its unit without running it, and `infix` gives the version a
  person reads."
  (:require [clojure.string :as str]))

;; --- Units ------------------------------------------------------------------

(def units
  "Unit keyword -> dimensions. Percentages and counts have none."
  {:usd           {:usd 1}
   :hours         {:hour 1}
   :months        {:month 1}
   :usd-per-hour  {:usd 1 :hour -1}
   :usd-per-month {:usd 1 :month -1}
   :usd-months    {:usd 1 :month 1}
   :percent       {}
   :count         {}})

(defn- combine-dims [f a b]
  (into {} (remove (comp zero? val)) (merge-with + a (update-vals b f))))

;; --- Reading a formula ------------------------------------------------------

(defn table-of
  "The table a symbol belongs to, as a symbol, or nil for a single value."
  [sym]
  (some-> (namespace sym) symbol))

(defn references
  "Every symbol a formula reads, not counting operators."
  [expr]
  (cond (symbol? expr) #{expr}
        (seq? expr)    (into #{} (mapcat references) (rest expr))
        :else          #{}))

;; --- Values -----------------------------------------------------------------
;; A value that can't be computed (bad input, division by zero) is nil, and nil
;; spreads to whatever depends on it. Nothing here throws on user input.

(defn- total [f]
  (fn [& args] (when (every? some? args) (apply f args))))

(defn- row-wise [f args]
  (if-let [n (some #(when (vector? %) (count %)) args)]
    (mapv (fn [i] (apply f (map #(if (vector? %) (nth % i) %) args))) (range n))
    (apply f args)))

(defn- quotient [a b]
  (when-not (zero? b) (/ (double a) b)))

(def ^:private row-ops
  {'+ (total +) '- (total -) '* (total *) '/ (total quotient)
   'min (total min) 'max (total max) '< (total <) '> (total >)})

(defn- over-column [f]
  (fn [column] (when (every? some? column) (f column))))

(def ^:private column-ops
  {'sum     (over-column #(reduce + 0 %))
   'largest (over-column #(when (seq %) (reduce max %)))
   'rows    count})

(def operators (into (set (keys row-ops)) (keys column-ops)))

(defn evaluate
  "The value of `expr` given `env`, a map of symbol -> number, vector or nil."
  [env expr]
  (cond
    (number? expr) expr
    (symbol? expr) (get env expr)
    :else (let [[op & args] expr
                values (map #(evaluate env %) args)]
            (if-let [f (column-ops op)]
              (f (first values))
              (row-wise (row-ops op) values)))))

;; --- Units of a formula -----------------------------------------------------
;; A type is {:dims m :table t}. `:table` is nil for a single value. A literal
;; zero has `:dims :any`, so `(max saved 0)` works for dollars and for hours.

(defn- fail [type expr data]
  (throw (ex-info (str (name type) " in " (pr-str expr))
                  (assoc data :type type :expr expr))))

(defn- one-table [expr types]
  (let [tables (distinct (keep :table types))]
    (when (next tables) (fail :aialae/mixed-tables expr {:tables tables}))
    (first tables)))

(defn- same-dims [expr types]
  (let [dims (distinct (remove #{:any} (map :dims types)))]
    (when (next dims) (fail :aialae/unit-mismatch expr {:dims dims}))
    (or (first dims) :any)))

(defn- known-dims [{:keys [dims]}] (if (= :any dims) {} dims))

(defn infer
  "The type of `expr` given `types`, a map of symbol -> type. Throws ex-info if
  the formula adds dollars to hours, mixes two tables, or names something that
  isn't there."
  [types expr]
  (cond
    (number? expr) {:dims (if (zero? expr) :any {}) :table nil}
    (symbol? expr) (or (types expr) (fail :aialae/unknown-name expr {}))
    :else
    (let [[op & args] expr
          ts (mapv #(infer types %) args)]
      (case op
        (+ - min max) {:dims (same-dims expr ts) :table (one-table expr ts)}
        (< >)         (do (same-dims expr ts) {:dims :truth :table (one-table expr ts)})
        *             {:dims (reduce (partial combine-dims identity) (map known-dims ts))
                       :table (one-table expr ts)}
        /             {:dims (reduce (partial combine-dims -) (map known-dims ts))
                       :table (one-table expr ts)}
        (sum largest rows)
        (let [t (first ts)]
          (when-not (:table t) (fail :aialae/not-a-column expr {}))
          {:dims (if (= 'rows op) {} (:dims t)) :table nil})
        (fail :aialae/unknown-operator expr {:op op})))))

;; --- Formulas people read ---------------------------------------------------

(def ^:private precedence {'+ 1 '- 1 '* 2 '/ 2 '< 0 '> 0})
(def ^:private signs {'+ " + " '- " − " '* " × " '/ " ÷ " '< " < " '> " > "})
(def ^:private phrases
  {'min "the lower of " 'max "the higher of " 'sum "total " 'largest "largest " 'rows "number of "})

(defn infix
  "`expr` as a person would write it. `show` turns a symbol or number into text."
  [show expr]
  (letfn [(go [expr]
            (if-not (seq? expr)
              [3 (show expr)]
              (let [[op & args] expr
                    parts (map go args)]
                (if-let [p (precedence op)]
                  [p (str/join (signs op)
                               (map-indexed
                                (fn [i [q s]]
                                  ;; a − (b + c) and a ÷ (b × c) keep their brackets
                                  (if (or (< q p) (and (pos? i) (= q p) (#{'- '/} op)))
                                    (str "(" s ")") s))
                                parts))]
                  ;; "the higher of a and b" needs brackets inside a bigger formula
                  [(if (next args) 0 3)
                   (str (phrases op) (str/join " and " (map second parts)))]))))]
    (second (go expr))))
