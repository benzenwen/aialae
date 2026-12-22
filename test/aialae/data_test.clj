(ns aialae.data-test
  "The data files are correct, and the checker that says so catches mistakes."
  (:require [aialae.catalog :as catalog]
            [aialae.engine :as engine]
            [aialae.schema :as schema]
            [aialae.site :as site]
            [clojure.test :refer [deftest is testing]]))

(deftest everything-on-the-site-is-valid
  (is (nil? (site/data-problems))))

(deftest every-preset-gives-a-full-answer
  (doseq [{:calc/keys [id presets formulas] :as calc} catalog/calculators
          preset (cons nil presets)
          :let [{:keys [env errors]} (engine/run calc (engine/default-entry calc preset))]]
    (testing [id (:label preset)]
      (is (empty? errors))
      (is (engine/conclusion calc env))
      (is (every? #(some? (env (:id %))) formulas)))))

(def calc (catalog/by-id :savings-split))
(defn- found [c] (set (map :problem (schema/problems c))))

(deftest the-checker-catches-mistakes
  (is (contains? (found (assoc-in calc [:calc/formulas 0 :expr] '(+ hours rate))) :aialae/unit-mismatch))
  (is (contains? (found (assoc-in calc [:calc/formulas 0 :expr] '(* hours rate))) :wrong-unit))
  (is (contains? (found (assoc-in calc [:calc/formulas 0 :expr] '(* hours typo))) :aialae/unknown-name))
  (is (contains? (found (assoc-in calc [:calc/formulas 0 :expr] '(- hours-after hours))) :aialae/circular-formula))
  (is (contains? (found (assoc calc :calc/watch 'nope)) :unknown-value))
  (is (contains? (found (assoc-in calc [:calc/presets 0 :inputs 'nope] 1)) :unknown-input))
  (is (contains? (found (assoc-in calc [:calc/formulas 0 :expr] '(launch hours))) :shape))
  (is (contains? (found (dissoc calc :calc/cautions)) :shape))
  (is (contains? (found (update calc :calc/conclusions conj '{:when (+ hours hours) :say ["x"]})) :not-a-test))
  (is (contains? (found (assoc-in (catalog/by-id :defense-share) [:calc/tables 0 :rows 0] ["A" 1])) :row-width)))
