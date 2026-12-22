(ns aialae.jurisdiction-test
  (:require [aialae.jurisdiction :as j]
            [aialae.jurisdiction.schema :as schema]
            [clojure.test :refer [deftest is testing]]))

(def data {:naic j/naic :figures j/figures :laws j/laws})
(defn- near? [tolerance a b] (<= (abs (- a b)) tolerance))
(defn- figure [id] (:figure/value (first (filter #(= id (:figure/id %)) j/figures))))

(deftest the-state-data-is-valid
  (is (nil? (schema/problems data))))

(deftest the-checker-catches-mistakes
  (let [found (fn [d] (set (map :problem (schema/problems d))))]
    (is (= #{:shape} (found (assoc-in data [:figures 0 :figure/source :url] "http://plain"))))
    (is (= #{:shape} (found (assoc-in data [:figures 0 :figure/measure] :expense-to-loss)))
        "a dollar amount can't be a ratio")
    (is (= #{:shape} (found (update-in data [:laws 0] dissoc :law/read))))
    (is (= #{:duplicate} (found (update data :laws #(conj % (first %))))))))

(deftest defense-cost-by-hand
  (let [naic {:adjusting {:gl {:adjusting-k 10 :losses-k 100}}}
        {:keys [of-premium of-losses amount-k]}
        (j/defense-cost naic {:state "FL" :line :gl :premium-k 1000 :losses 0.5 :lae 0.2})]
    ;; 20 of claim expense, less 10% of 50 in losses, leaves 15 of defense cost.
    (is (near? 1e-9 0.15 of-premium))
    (is (near? 1e-9 0.30 of-losses))
    (is (near? 1e-6 150 amount-k)))
  (testing "no ratio to losses when losses aren't positive"
    (is (nil? (:of-losses (j/defense-cost {:adjusting {:gl {:adjusting-k 1 :losses-k 10}}}
                                          {:state "FL" :line :gl :premium-k 1 :losses 0.0 :lae 0.1}))))))

(deftest our-split-agrees-with-published-defense-cost
  (doseq [{:keys [state line dcc]} (:checks j/naic)]
    (testing [state line]
      (is (near? 0.0035 dcc (:of-premium (j/defense-cost-in j/naic state line)))))))

(deftest worked-out-figures-match-their-inputs
  (is (near? 1 (figure :fl-wc-defense-fees-per-petition) (/ (figure :fl-wc-defense-fees) 85086.0)))
  (is (near? 0.0006 (figure :fl-wc-dcc) (/ (- 0.545 0.480) 0.480)))
  (is (near? 0.0006 (figure :tx-gl-dcc-2024) (/ (+ 388006733.0 208918070) (+ 4057157368 859166161))))
  (is (near? 0.0006 (figure :tx-gl-dcc-2025) (/ (+ 319257076.0 224921517) (+ 4079818936 845671145))))
  (is (near? 0.0006 (figure :tx-cmp-liability-dcc-2024) (/ 197795789.0 709737057)))
  (is (near? 0.0006 (figure :tx-cmp-liability-dcc-2025) (/ 256230133.0 784405987))))

(deftest florida-comp-agrees-across-three-sources
  (let [split (:of-losses (j/defense-cost-in j/naic "FL" :wc))]
    (is (near? 0.005 split (figure :fl-wc-dcc)))
    (is (near? 0.005 split (figure :fl-wc-alae-map)))))
