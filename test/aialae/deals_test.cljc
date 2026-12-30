(ns aialae.deals-test
  (:require [aialae.catalog :as catalog]
            [aialae.deals.model :as m]
            [aialae.deals.views :as v]
            [aialae.engine :as engine]
            [clojure.test :refer [deftest is testing]]))

(defn- close? [a b] (< (abs (- a b)) 0.001))
(def d m/defaults)

(deftest agrees-with-the-front-page-calculator
  (let [calc (catalog/by-id :fee-deal)]
    (doseq [pace [0.4 0.8 1 1.5 2.5] share [0 0.25 0.5 1] over [0 0.5 1] cost [60 100 140]
            :let [vals (assoc d :pace pace :share share :over-share over :cost cost)
                  env  (:env (engine/run calc (engine/default-entry calc {:inputs {'pace pace 'client-share share 'over-share over 'cost cost}})))]]
      (testing [pace share over cost]
        (is (close? (env 'top-share) (m/break-even vals)))
        (doseq [[deal pays keeps] [[:hourly 'hourly 'hourly-keeps] [:flat 'flat 'flat-keeps] [:shared 'shared 'shared-keeps]]]
          (is (close? (env pays) (m/client-pays vals deal pace)))
          (is (close? (env keeps) (m/firm-keeps vals deal pace))))))))

(deftest the-worked-example
  (is (= [-2000 2000 1000] (map #(#?(:clj Math/round :cljs js/Math.round) (double (m/firm-change d % 0.8))) m/deals)))
  (testing "an even split pays the firm nothing" (is (close? 0 (m/firm-change (assoc d :share 0.5) :shared 0.8))))
  (testing "idle hours are worth nothing" (is (close? 0 (m/firm-change (assoc d :idle? true) :flat 0.8))))
  (testing "extra hours paid at cost leave the firm even" (is (close? 0 (m/firm-change d :shared 2)))))

(deftest payback
  (is (close? 2 (m/payback d :shared)))
  (is (close? 1 (m/payback d :flat)))
  (is (nil? (m/payback d :hourly)))
  (is (nil? (m/payback (assoc d :term 1) :shared)))
  (is (close? 0 (m/gain-after d :shared 2)))
  (is (= (m/gain-after d :shared 3) (m/gain-after d :shared 6))))

(deftest the-clients-test
  (is (close? 0.75 (m/cheaper-below d :shared)))
  (testing "both sides of the line"
    (let [gap #(- (m/client-average d :hourly %) (m/client-average d :shared 1))]
      (is (pos? (gap 0.7))) (is (neg? (gap 0.8)))))
  (is (nil? (m/cheaper-below (assoc d :quick 0) :shared))))

(deftest every-answer-leads-somewhere
  (let [ids (map :id m/switches)
        all (reduce (fn [ms id] (mapcat #(vector (assoc % id true) (assoc % id false)) ms)) [{}] ids)]
    (is (= 64 (count all)))
    (is (= (set (keys m/choices)) (set (map m/choose all))))
    (is (every? #(= :stop (m/choose %)) (remove :allowed all)))))

(deftest every-step-has-words-and-numbers-at-the-extremes
  (doseq [{:keys [id controls]} v/steps
          setting (into [d (assoc d :idle? true)]
                        (for [c controls :when (m/input-by-id c) k [:min :max]] (assoc d c (k (m/input-by-id c)))))
          :let [text (pr-str (v/page {:step id :values setting :switches m/all-yes}))]]
    (is (not (re-find #"NaN|Infinity|n/a" text)) [id setting])))

(deftest moving-through-the-steps
  (is (= :flat (:step (v/move v/initial 1))))
  (is (= v/initial (v/move v/initial -1)))
  (is (= v/initial (v/go v/initial :nowhere)))
  (is (= 1 (get-in (v/set-value v/initial :share "7") [:values :share])))
  (is (= v/initial (v/set-value v/initial :share "abc")))
  (let [idle (v/toggle v/initial :idle?)]
    (is (false? (get-in idle [:switches :fill])))
    (is (= v/initial (v/toggle idle :fill)))))
