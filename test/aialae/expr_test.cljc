(ns aialae.expr-test
  (:require [aialae.expr :as expr]
            [clojure.test :refer [deftest is testing]]))

(deftest values
  (is (= 14 (expr/evaluate {'a 2 'b 5} '(+ (* a b) 4))))
  (testing "columns work row by row and reduce to one value"
    (is (= [20 60] (expr/evaluate {'t/x [2 6] 'k 10} '(* t/x k))))
    (is (= 8 (expr/evaluate {'t/x [2 6]} '(sum t/x))))
    (is (= 6 (expr/evaluate {'t/x [2 6]} '(largest t/x))))
    (is (= 2 (expr/evaluate {'t/x [2 6]} '(rows t/x)))))
  (testing "what can't be computed is nil, and nil spreads"
    (is (nil? (expr/evaluate {'a 1 'b 0} '(+ 1 (/ a b)))))
    (is (nil? (expr/evaluate {'a nil} '(* a 2))))
    (is (nil? (expr/evaluate {'t/x [1 nil]} '(sum t/x))))
    (is (nil? (expr/evaluate {'t/x []} '(largest t/x))))))

(def types
  {'hours {:dims {:hour 1}} 'rate {:dims {:usd 1 :hour -1}} 'cut {:dims {}}
   't/x {:dims {:usd 1} :table 't} 'u/x {:dims {:usd 1} :table 'u}})

(defn- problem [e]
  (try (expr/infer types e) :fine
       (catch #?(:clj Exception :cljs :default) x (:type (ex-data x)))))

(deftest units
  (is (= {:usd 1} (:dims (expr/infer types '(* hours rate (- 1 cut))))))
  (is (= {} (:dims (expr/infer types '(/ t/x (sum t/x))))))
  (is (= {:hour 1} (:dims (expr/infer types '(max hours 0)))) "zero fits any unit")
  (is (= :aialae/unit-mismatch (problem '(+ hours rate))))
  (is (= :aialae/unit-mismatch (problem '(- 1 hours))))
  (is (= :aialae/mixed-tables (problem '(+ t/x u/x))))
  (is (= :aialae/not-a-column (problem '(sum hours))))
  (is (= :aialae/unknown-name (problem '(* hours nope)))))

(deftest reading
  (is (= "a × (1 − b)" (expr/infix str '(* a (- 1 b)))))
  (is (= "a − (b − c)" (expr/infix str '(- a (- b c)))))
  (is (= "a ÷ (b × c)" (expr/infix str '(/ a (* b c)))))
  (is (= "(the higher of a and 0) × b" (expr/infix str '(* (max a 0) b))))
  (is (= "a ÷ total t/x" (expr/infix str '(/ a (sum t/x)))))
  (is (= "a × b + c" (expr/infix str '(+ (* a b) c)))))
