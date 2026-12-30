(ns aialae.deals.chart
  "Two small charts as hiccup: lines over a slider's range, and low-to-high
  ranges. `side` is :payer or :firm and sets the color.")

(def ^:private W 440)
(def ^:private H 270)
(def ^:private left 66)
(def ^:private right 96)
(def ^:private top 14)
(def ^:private bottom 44)

(defn nice-step [span]
  (let [steps (for [m [1 10 100 1000 10000 100000 1000000 10000000] k [1 2 5]] (* m k))]
    (or (first (filter #(<= (/ span %) 5) steps)) (last steps))))

(defn ticks [lo hi]
  (let [s (nice-step (- hi lo))]
    (loop [x (* s (quot lo s)) out []]
      (cond (> x hi) out (< x lo) (recur (+ x s) out) :else (recur (+ x s) (conj out x))))))

(defn short-usd [x]
  (let [a (max x (- x))
        n (fn [y] (let [r (/ (quot (+ (* y 10) 0.5) 1) 10)] (if (== r (quot r 1)) (str (long r)) (str (double r)))))]
    (str (when (neg? x) "−") "$" (cond (>= a 1000000) (str (n (/ a 1000000)) "m") (>= a 1000) (str (n (/ a 1000)) "k") :else (long a)))))

(defn spread-labels
  "Moves label heights apart so none sits within `gap` of the next."
  [ys gap lo hi]
  (let [order (sort-by second (map-indexed vector ys))
        down  (reductions (fn [[_ p] [i y]] [i (max y (+ p gap))]) (first order) (rest order))
        shift (max 0 (- (second (last down)) hi))]
    (into {} (map (fn [[i y]] [i (max lo (- y shift))])) down)))

(defn- range-of [ys] (let [lo (min 0 (apply min ys)) hi (max 0 (apply max ys)) pad (* 0.06 (max 1 (- hi lo)))]
                       [(if (neg? lo) (- lo pad) 0) (+ hi pad)]))

(defn- close-range
  "Just around the values, for lines that sit far from zero and close together."
  [ys]
  (let [lo (apply min ys) hi (apply max ys) pad (max 1 (* 0.15 (- hi lo)))] [(- lo pad) (+ hi pad)]))

(defn lines
  "`series` is [{:label :f :on?} ...], where f takes x. `bends` are the x values
  between the ends where a line can change slope. `fit?` lets the scale start
  above zero."
  [{:keys [title side x0 x1 bends x-ticks x-label series mark mark-label fit?]}]
  (let [xs   (sort (distinct (concat [x0 x1] bends)))
        [lo hi] ((if fit? close-range range-of) (for [{:keys [f]} series x xs] (f x)))
        hi   (if mark-label (+ hi (* 0.12 (- hi lo))) hi)
        sx   #(double (+ left (* (- W left right) (/ (- % x0) (- x1 x0)))))
        sy   #(double (- H bottom (* (- H top bottom) (/ (- % lo) (- hi lo)))))
        ends (spread-labels (map #(sy ((:f %) x1)) series) 19 (+ top 6) (- H bottom 2))]
    [:figure.chart {:class (str "for-" (name side))}
     [:figcaption title]
     [:svg {:viewBox (str "0 0 " W " " H) :role "img" :aria-label (str title ". The table below has the numbers.")}
      (for [y (ticks lo hi)]
        [:g {:replicant/key (str "y" y)}
         [:line {:class (if (zero? y) "axis" "grid") :x1 left :x2 (- W right) :y1 (sy y) :y2 (sy y)}]
         [:text {:x (- left 8) :y (+ 5 (sy y)) :text-anchor "end"} (short-usd y)]])
      (for [[x label] x-ticks]
        [:text {:replicant/key (str "x" x) :x (sx x) :y (- H 24) :text-anchor "middle"} label])
      [:text.x-label {:x (/ (+ left (- W right)) 2) :y (- H 4) :text-anchor "middle"} x-label]
      (when mark
        [:g [:line.mark {:x1 (sx mark) :x2 (sx mark) :y1 top :y2 (- H bottom)}]
         (when mark-label [:text {:x (+ 6 (sx mark)) :y (+ top 10)} mark-label])])
      (for [[i {:keys [label f on?]}] (sort-by (comp boolean :on? second) (map-indexed vector series))]
        [:g {:replicant/key label :class (if on? "on" "off")}
         [:polyline {:points (apply str (interpose " " (for [x xs] (str (sx x) "," (sy (f x))))))}]
         (when mark [:circle {:cx (sx mark) :cy (sy (f mark)) :r 5}])
         [:text {:x (+ 8 (- W right)) :y (+ 5 (ends i))} label]])]]))

(defn ranges
  "`rows` is [{:label :low :avg :high} ...]."
  [{:keys [title side rows]}]
  (let [[lo hi] (range-of (mapcat (juxt :low :high) rows))
        x0 86 x1 (- W 26)
        sx #(double (+ x0 (* (- x1 x0) (/ (- % lo) (- hi lo)))))
        gap 68]
    [:figure.chart {:class (str "for-" (name side))}
     [:figcaption title]
     [:svg {:viewBox (str "0 0 " W " " (+ 34 (* gap (count rows)))) :role "img" :aria-label (str title ". The table below has the numbers.")}
      (for [x (ticks lo hi)]
        [:g {:replicant/key (str "x" x)}
         [:line {:class (if (zero? x) "axis" "grid") :x1 (sx x) :x2 (sx x) :y1 4 :y2 (+ 6 (* gap (count rows)))}]
         [:text {:x (sx x) :y (+ 26 (* gap (count rows))) :text-anchor "middle"} (short-usd x)]])
      (map-indexed
       (fn [i {:keys [label low avg high]}]
         (let [y (+ 42 (* gap i))]
           [:g.on {:replicant/key label}
            [:text {:x 0 :y (+ y 5)} label]
            [:line.span {:x1 (sx low) :x2 (sx high) :y1 y :y2 y}]
            [:circle {:cx (sx avg) :cy y :r 7}]
            [:text.value {:x (sx avg) :y (- y 15) :text-anchor "middle"} (short-usd avg)]]))
       rows)]]))
