(ns aialae.engine-test
  (:require [aialae.engine :as engine]
            [aialae.format :as fmt]
            [clojure.test :refer [deftest is testing]]))

(def calc
  '{:calc/inputs [{:id a :label "A" :unit :usd :default 100 :min 0}
                  {:id p :label "P" :unit :percent :default 0.5 :min 0 :max 1}]
    :calc/tables [{:id t :columns [{:id t/name} {:id t/x :unit :usd}] :rows [["one" 10] ["two" 30]]}]
    :calc/formulas [{:id total :unit :usd :expr (+ part (sum t/each))}
                    {:id part :unit :usd :expr (* a p)}
                    {:id t/each :unit :usd :expr (/ a (rows t/x))}]
    :calc/conclusions [{:when (> total 1000) :say ["big " total]} {:say ["small " total]}]
    :calc/watch total})

(def entry (engine/default-entry calc))
(defn- env [e] (:env (engine/run calc e)))

(deftest runs-in-dependency-order
  (is (= 50.0 (double (get (env entry) 'part))))
  (is (= [50.0 50.0] (get (env entry) 't/each)) "one value spreads over its table's rows")
  (is (= 150.0 (get (env entry) 'total))))

(deftest circular-formulas-are-refused
  (is (= :aialae/circular-formula
         (try (engine/formula-order '[{:id a :expr (+ b 1)} {:id b :expr (+ a 1)}])
              (catch #?(:clj Exception :cljs :default) e (:type (ex-data e)))))))

(deftest bad-typing-is-reported-not-thrown
  (let [{:keys [env errors]} (engine/run calc (assoc-in entry [:inputs 'a] "12x"))]
    (is (= {['a] "Enter a number"} errors))
    (is (nil? (get env 'total)))
    (is (nil? (engine/conclusion calc env))))
  (is (= {['p] "Use 100% or less"} (:errors (engine/run calc (assoc-in entry [:inputs 'p] "140")))))
  (is (= {['a] "Use $0 or more"} (:errors (engine/run calc (assoc-in entry [:inputs 'a] "-5")))))
  (is (= {['t 1 't/x] "Enter a number"}
         (:errors (engine/run calc (assoc-in entry [:tables 't 1 't/x] ""))))))

(deftest an-empty-table-is-not-a-crash
  (is (nil? (get (env (assoc-in entry [:tables 't] [])) 'total-missing)))
  (is (= 50.0 (double (get (env (assoc-in entry [:tables 't] [])) 'total)))))

(deftest conclusions-pick-the-first-that-holds
  (is (= ["small " 'total] (engine/conclusion calc (env entry))))
  (is (= ["big " 'total] (engine/conclusion calc (env (assoc-in entry [:inputs 'a] "9,000"))))))

(deftest sensitivity-respects-limits
  (let [[first-mover] (engine/sensitivity calc (env entry))]
    (is (= 'a (:id first-mover)))
    (is (= [120.0 180.0] (map #(/ (fmt/parse :usd (fmt/field :usd %)) 1.0) [(:down first-mover) (:up first-mover)]))))
  (let [full (env (assoc-in entry [:inputs 'p] "100"))
        p    (some #(when (= 'p (:id %)) %) (engine/sensitivity calc full))]
    (is (= (get full 'total) (:up p)) "100% can't go up another 20%")))

(deftest numbers-as-text
  (is (= "$1,234,567" (fmt/number :usd 1234567.4)))
  (is (= "−$2,175" (fmt/number :usd -2175)))
  (is (= "$0" (fmt/number :usd -0.2)) "no minus sign on a rounded zero")
  (is (= "$225.59/hour" (fmt/number :usd-per-hour 225.588)))
  (is (= "$200/hour" (fmt/number :usd-per-hour 200)))
  (is (= "1 hour" (fmt/number :hours 1)))
  (is (= "42.5 months" (fmt/number :months 42.5)))
  (is (= "12.2%" (fmt/number :percent 0.1222)))
  (is (= "10%" (fmt/number :percent 0.1)))
  (is (= "n/a" (fmt/number :usd nil)))
  (is (= 1250.5 (fmt/parse :usd " $1,250.50 ")))
  (is (= 0.4 (fmt/parse :percent "40%")))
  (is (nil? (fmt/parse :usd "1e9")))
  (is (= "1,000" (fmt/field :usd 1000)))
  (is (= "35" (fmt/field :percent 0.35))))
