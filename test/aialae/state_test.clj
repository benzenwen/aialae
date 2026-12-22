(ns aialae.state-test
  (:require [aialae.codec :as codec]
            [aialae.catalog :as catalog]
            [aialae.state :as state]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(defn- after [& events] (reduce (fn [s e] (:state (state/handle s e))) state/initial events))
(defn- entry [s id] (get-in s [:entries id]))

(deftest typing-changes-one-field
  (let [s (after [:input/set :savings-split 'hours "250"])]
    (is (= "250" (get-in (entry s :savings-split) [:inputs 'hours])))
    (is (= (dissoc (:entries state/initial) :savings-split) (dissoc (:entries s) :savings-split)))))

(deftest rows-come-and-go
  (is (= 4 (count (get-in (entry (after [:row/add :defense-share 'carriers]) :defense-share) [:tables 'carriers]))))
  (is (= ["Carrier A" "Carrier C"]
         (map 'carriers/name (get-in (entry (after [:row/remove :defense-share 'carriers 1]) :defense-share) [:tables 'carriers])))))

(deftest undo-walks-back-one-step-at-a-time
  (let [steps [[:input/set :savings-split 'hours "2"] [:preset/apply :savings-split 2] [:entry/reset :savings-split]]
        s     (apply after steps)]
    (is (= "600" (get-in (entry (:state (state/handle s [:entry/undo :savings-split])) :savings-split) [:inputs 'hours])))
    (is (= (:entries state/initial)
           (:entries (apply after (concat steps (repeat 9 [:entry/undo :savings-split]))))))))

(deftest copying-asks-for-an-effect-and-changes-nothing
  (let [s (after [:input/set :savings-split 'hours "250"])
        {next-state :state [[effect link]] :effects} (state/handle s [:link/copy :savings-split])]
    (is (= s next-state))
    (is (= :copy-link effect))
    (is (= (entry s :savings-split) (codec/decode (catalog/by-id :savings-split) link)))))

(deftest a-summary-stands-on-its-own
  (doseq [{:calc/keys [id title]} catalog/calculators
          :let [[[_ text]] (:effects (state/handle state/initial [:summary/copy id]))]]
    (is (str/starts-with? text title))
    (is (str/includes? text "not legal or actuarial advice"))
    (is (not (re-find #"nil|n/a|NaN" text)) (str id))))
