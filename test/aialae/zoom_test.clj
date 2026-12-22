(ns aialae.zoom-test
  (:require [aialae.jurisdiction :as jurisdiction]
            [aialae.site :as site]
            [aialae.state :as state]
            [aialae.views :as views]
            [aialae.zoom :as zoom]
            [aialae.zoom.schema :as schema]
            [clojure.string :as str]
            [clojure.test :refer [are deftest is testing]]))

(defn- near? [a b] (< (abs (- a b)) (* 1e-6 (max 1e-9 (abs a) (abs b)))))
(defn- after [& events] (reduce (fn [s e] (:state (state/handle s e))) state/initial events))
(defn- level [s id] ((zoom/picture s) (zoom/level-index id)))
(def levels (zoom/picture state/initial))
(def placed (zoom/layout levels))
(def frame (zoom/frame [760 560]))

;; --- Data -------------------------------------------------------------------

(deftest the-data-is-valid (is (nil? (schema/problems))))

(deftest the-checker-catches-mistakes
  (let [found #(set (map :problem (schema/problems %)))]
    (is (contains? (found (assoc-in zoom/data [:levels 0 :level/amount] 'typo)) :not-dollars))
    (is (contains? (found (assoc-in zoom/data [:levels 0 :level/amount] 'fl-losses)) :not-dollars))
    (is (contains? (found (assoc-in zoom/data [:levels 0 :level/sources] [])) :no-source))
    (is (contains? (found (assoc-in zoom/data [:levels 0 :level/sources] [:nope])) :unknown-source))))

;; --- Levels, checked against numbers worked out by hand ----------------------

(deftest amounts-match-the-sources
  (are [id amount] (near? amount (:amount (level state/initial id)))
    :economy   29380991e6
    :insurance 1014454341e3
    :liability 116756367e3
    :florida   8226071e3
    ;; 8,226,071 x (18.6% - 3,024,596 / 53,784,766 x 70.0%) thousand
    :defense   1206232997.3
    ;; hours 205, less 59.4 cut, plus 14.85 checking, at $210, plus $36,000
    :case      69694.5
    ;; depositions: 45 x 80% + 45 x 20% x 25% = 38.25 hours
    :task      8032.5
    :hour      210))

(deftest every-level-adds-up
  (doseq [s [state/initial (after [:preset/apply :zoom 1]) (after [:preset/apply :zoom 2])]
          {:keys [id amount parts inflow]} (zoom/picture s)]
    (testing id
      (is (near? (+ amount (:amount inflow 0)) (reduce + (map :amount parts))))
      (is (every? #(and (pos? (:amount %)) (not (str/blank? (:label %)))) parts)))))

(deftest florida-spent-more-than-its-premium
  ;; Shares of premium: 70.0 + 18.6 + 20.8 + 6.3 + 1.0 = 116.7
  (is (near? (* 0.167 8226071e3) (get-in (level state/initial :florida) [:inflow :amount]))))

(deftest editing-the-case-moves-every-level-above-it-that-we-made-up
  (let [s    (after [:cell/set :zoom 'costs 0 'costs/amount "35000"])
        rise #(- (:amount (level s %)) (:amount (level state/initial %)))]
    (doseq [id [:case :lawyer :firm :insurer]] (is (near? 10000 (rise id)) id))
    (doseq [id [:defense :florida :economy]] (is (zero? (rise id)) id))))

(deftest a-half-typed-number-leaves-the-picture-alone
  (is (= levels (zoom/picture (after [:cell/set :zoom 'tasks 0 'tasks/hours ""]))))
  (testing "and so does a case with nothing in it"
    (is (= levels (zoom/picture (after [:input/set :zoom 'rate "0"]))))))

;; --- Layout and camera --------------------------------------------------------

(deftest bands-never-overlap
  (doseq [preset [0 1 2]
          {:keys [id bands top bottom]} (zoom/layout (zoom/picture (after [:preset/apply :zoom preset])))]
    (testing id
      (doseq [[a b] (partition 2 1 bands)] (is (< (+ (:to a) (:h a)) (:to b))))
      (is (<= top (:to (first bands))))
      (is (>= bottom (+ (:to (peek bands)) (:h (peek bands))))))))

(deftest dollars-per-pixel-is-the-same-everywhere-in-the-picture
  (doseq [at (range 0 10.01 0.23)]
    (let [scales (for [[i {:keys [scale]}] (zoom/views frame placed at)] (/ (:amount (placed i)) scale))]
      (is (every? #(near? (first scales) %) scales) at))))

(deftest flying-is-smooth
  (testing "position 3 is level 3's own view"
    (doseq [i (range (count placed))
            :let [[_ view] (some #(when (= i (first %)) %) (zoom/views frame placed i))
                  whole (zoom/home frame (placed i))]]
      (is (every? #(near? (+ 1000 (whole %)) (+ 1000 (view %))) [:scale :x :y]) i)))
  (testing "and arriving at a level matches leaving from it"
    (doseq [i (range 1 (count placed))
            :let [at #(second (some (fn [v] (when (= i (first v)) v)) (zoom/views frame placed %)))
                  a (at (- i 1e-7)) b (at i)]]
      (is (every? #(< (abs (- (a %) (b %))) 0.01) [:scale :x :y]) i))))

(deftest the-ruler-is-a-power-of-ten
  (is (= 10 (:power (zoom/scale-bar 1e8 150))))
  (is (near? 100 (:px (zoom/scale-bar 1e8 150)))))

;; --- Motion -------------------------------------------------------------------

(defn- run-out [z] (zoom/handle z :zoom/tick 1e9))

(deftest flying
  (is (= 4 (:at (run-out (zoom/handle zoom/initial :zoom/go 4)))))
  (is (== 1 (:at (run-out (zoom/handle zoom/initial :zoom/step 1)))))
  (is (nil? (:motion (zoom/handle zoom/initial :zoom/step -1))) "nothing above the top")
  (is (= 2.5 (:at (zoom/handle zoom/initial :zoom/scrub "2.5"))))
  (is (= 0 (:at (zoom/handle zoom/initial :zoom/scrub "junk"))))
  (is (= zoom/last-level (:at (zoom/handle zoom/initial :zoom/scrub "999")))))

(deftest the-film-goes-down-pauses-and-comes-back
  (let [film  (zoom/handle zoom/initial :zoom/play nil)
        steps (iterate #(zoom/handle % :zoom/tick 50) film)
        path  (map :at (take-while :motion steps))]
    (is (apply <= path))
    (is (< 25 (/ (* 50 (count path)) 1000.0) 35) "about half a minute")
    (is (some #{1} (map #(if (== % 1) 1 %) path)) "rests on a level")
    (let [end (run-out film)]
      (is (= zoom/last-level (:at end)))
      (is (= 0 (:at (run-out (zoom/handle end :zoom/play nil)))))))
  (is (nil? (:motion (-> zoom/initial (zoom/handle :zoom/play nil) (zoom/handle :zoom/play nil)))) "again to pause"))

(deftest editing-flies-to-the-case
  (let [edit [:input/set :zoom 'rate "300"]]
    (is (= (zoom/level-index :case) (get-in (after edit) [:zoom :motion :to])))
    (is (nil? (get-in (after [:zoom/scrub :zoom "9"] edit) [:zoom :motion])))))

;; By hand: 59.4 hours cut less 14.85 checking is 44.55 hours, or $9,355.50.
;; That's 11.8% of the $79,050 bill and 21.7% of the $43,050 in fees.
(deftest the-firm-loses-a-bigger-share-than-the-insurer-saves
  (let [html (site/render (views/page {:mode :site} :zoom (after [:zoom/scrub :zoom "6"])))]
    (doseq [s ["$9,356" "11.8%" "21.7%"]] (is (str/includes? html s)))))

;; --- Page ---------------------------------------------------------------------

(deftest every-level-draws
  (doseq [size [[760 560] [390 300] [320 200]], at (range 0 10.01 0.5)
          :let [html (site/render (views/page {:mode :site} :zoom (after [:zoom/size :zoom size] [:zoom/scrub :zoom (str at)])))]]
    (is (not (re-find #"NaN|(?<!\w)n/a(?!\w)|>nil<|Infinity" html)) [size at])))

(deftest naic-numbers-carry-the-naic-warning
  (doseq [[i {:level/keys [sources]}] (map-indexed vector (:levels zoom/data)) :when (some #{:naic} sources)
          :let [html (site/render (views/page {:mode :site} :zoom (after [:zoom/scrub :zoom (str i)])))]]
    (is (str/includes? html (subs (:disclaimer jurisdiction/naic) 0 30)) i)))
