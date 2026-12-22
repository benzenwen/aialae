(ns aialae.zoom.view
  "Draws the zoom as hiccup. Positions come from `aialae.zoom`; this only turns
  them into shapes and words."
  (:require [aialae.format :as fmt]
            [aialae.zoom :as zoom]
            [clojure.string :as str]))

(defn- round1 [n] (/ (Math/round (* 10.0 n)) 10.0))

(defn- points [& parts] (str/join " " (map #(if (number? %) (round1 %) %) parts)))

(defn- curve
  "Where a fan's curves begin, bend and end on screen."
  [{:keys [reach]} {:keys [scale x]}]
  (let [at #(+ x (* scale reach %))]
    {:start (at 0.24) :mid (at 0.54) :end (at 0.84) :edge (at 1)}))

(defn- band-path [{:keys [start mid end edge]} {:keys [scale y]} {:keys [from to h]}]
  (let [sy #(+ y (* scale %))
        a (sy from) b (sy to) c (sy (+ to h)) d (sy (+ from h))]
    (points "M" start a "C" mid a mid b end b "L" edge b "L" edge c "L" end c
            "C" mid c mid d start d "Z")))

(defn- inflow-path
  "Money joining the trunk from above, which it meets where the fan starts."
  [{:keys [start]} {:keys [scale x y]} share]
  (let [sy   #(+ y (* scale %))
        left (- x 40)
        bend (/ (+ x start) 2)
        up   0.09
        [a b c d] (map sy [(- (+ share up)) (- share) 0 (- up)])]
    (points "M" left a "L" x a "C" bend a bend b start b "L" start c "C" bend c bend d x d "L" left d "Z")))

(defn- middle-line [{:keys [start mid end edge]} {:keys [scale y]} {:keys [from to h]} part x0]
  (let [a (+ y (* scale (+ from (* h part))))
        b (+ y (* scale (+ to (* h part))))]
    (points "M" x0 a "L" start a "C" mid a mid b end b "L" edge b)))

(defn- risk-line
  "Runs along the bottom of the money, the other way."
  [{:keys [start mid end edge]} {:keys [scale y]} next-band x0]
  (let [below 9
        a (+ y scale below)]
    (if next-band
      (let [b (+ y (* scale (+ (:to next-band) (:h next-band))) below)]
        (points "M" edge b "L" end b "C" mid b mid a start a "L" x0 a))
      (points "M" start a "L" x0 a))))

(defn- label-strength [at i] (-> (- 1.25 (* 3 (abs (- at i)))) (max 0) (min 1)))

(defn- labels [{:keys [small?]} i {:keys [bands share]} {:keys [scale y]} {:keys [edge]} strength]
  (for [[n {:keys [label amount to h next?]}] (map-indexed vector bands)
        :let [at #(+ y (* scale %))]]
    ;; The next level is already drawn at the end of its band, so its name goes underneath.
    [:text {:replicant/key (str "label-" i "-" n) :opacity (round1 strength) :dy "0.35em"
            :class (when next? "next")
            :text-anchor (if next? "end" "start")
            :x (round1 (if next?
                         ;; On a narrow stage, keep a long name clear of the word Risk at the left.
                         (max (+ edge (* scale share 0.5)) (if small? (+ 66 (* 6.9 (+ 7 (count label)))) 0))
                         (+ edge (if small? 7 12))))
            :y (round1 (if next? (+ (at (+ to h)) (if small? 20 25)) (at (+ to (/ h 2)))))}
     label " " [:tspan.amount (fmt/short-usd amount)]]))

(defn- directions [{:keys [small?]} {:keys [scale y]} strength]
  (list
   (when-not small? [:text.money-way {:replicant/key "money" :x 14 :y (round1 (+ y 20)) :opacity (round1 strength)} "Money →"])
   [:text.risk-way {:replicant/key "risk" :x 14 :y (round1 (+ y scale (if small? 24 28))) :opacity (round1 strength)} "← Risk"]))

(defn- scene [frame at [i view] level clickable?]
  (let [c     (curve frame view)
        bands (:bands level)
        sy    #(+ (:y view) (* (:scale view) %))
        next-band (some #(when (:next? %) %) bands)
        x0    (min -40 (- (:x view) 40))
        ;; The band above already covers a deeper level's trunk up to where it starts.
        left  (if (pos? (:x view)) (- (:x view) 1) x0)
        strength (label-strength at i)]
    ;; Every child has a key. Replicant 2025.12.1 throws in mid-flight when keyed
    ;; and unkeyed children come and go together.
    [:g {:replicant/key (str "scene-" i)}
     (when-let [{:keys [amount]} (:inflow level)]
       [:path.band.inflow {:replicant/key "joining" :d (inflow-path c view (/ amount (:amount level)))}])
     [:path.band.trunk {:replicant/key "trunk" :d (points "M" left (sy 0) "L" (+ 0.6 (:start c)) (sy 0) "L" (+ 0.6 (:start c)) (sy 1) "L" left (sy 1) "Z")}]
     (for [[n {:keys [tone next?] :as band}] (map-indexed vector bands)]
       [:path.band {:replicant/key (str "band-" n)
                    :class (if next? "trunk" (name (or tone :rest)))
                    :d (band-path c view band)}])
     (when next-band
       (let [thick (* (:scale view) (:h next-band))]
         (for [part [0.25 0.5 0.75]
               :when (> thick 14)]
           [:path.current {:replicant/key (str "current-" part) :d (middle-line c view next-band part left)}])))
     [:path.risk-line {:replicant/key "risk-line" :d (risk-line c view next-band left)}]
     (when (and next-band clickable?)
       [:path.hit {:replicant/key "hit" :d (band-path c view next-band) :on {:click [:zoom/go :zoom (inc i)]}}])
     (when (= :hour (:id level))
       [:path.tenths {:replicant/key "tenths" :d (apply points (mapcat (fn [n] ["M" left (sy (/ n 10.0)) "L" (:start c) (sy (/ n 10.0))]) (range 1 10)))}])
     (when (pos? strength)
       (list
        (when-let [{:keys [label amount]} (:inflow level)]
          [:text {:replicant/key "inflow" :x 14 :dy "0.35em" :opacity (round1 strength)
                  :y (round1 (- (sy (- (+ 0.09 (/ amount (:amount level))))) 11))}
           (when-not (:small? frame) (str label " ")) [:tspan.amount "+" (fmt/short-usd amount)]])
        (directions frame view strength)
        (labels frame i level view c strength)))]))

(def ^:private powers
  {-1 "10 cents" 0 "$1" 1 "$10" 2 "$100" 3 "$1,000" 4 "$10,000" 5 "$100,000" 6 "$1 million" 7 "$10 million"
   8 "$100 million" 9 "$1 billion" 10 "$10 billion" 11 "$100 billion" 12 "$1 trillion" 13 "$10 trillion"})

(defn- ruler [{:keys [w h small?]} {:keys [amount]} {:keys [scale]}]
  (let [{:keys [power px]} (zoom/scale-bar (/ amount scale) (if small? 36 80))
        x  (- w (if small? 14 20))
        y0 (if small? (- h 6 px) 22)
        y1 (+ y0 px)]
    (when-let [label (powers power)]
      [:g.ruler {:replicant/key "ruler"}
       [:path {:d (points "M" (- x 7) y0 "L" x y0 "L" x y1 "L" (- x 7) y1)}]
       [:text {:x (- x 13) :y (round1 (/ (+ y0 y1) 2)) :dy "0.35em" :text-anchor "end"} label]])))

(defn- nearest [at] (int (Math/round (double at))))

(defn- drawing [{:keys [at size]} levels]
  (let [frame  (zoom/frame size)
        placed (zoom/layout levels)
        seen   (vec (zoom/views frame placed at))
        i      (nearest at)
        [_ here] (or (some #(when (= i (first %)) %) seen) (first seen))
        [w h]  size]
    [:svg.flows {:viewBox (str "0 0 " w " " h) :role "img"
                 :aria-label (str (:name (levels i)) ", " (fmt/words-usd (:amount (levels i))) ", splits into "
                                  (str/join ", " (for [{:keys [label amount]} (:parts (levels i))]
                                                   (str label " " (fmt/words-usd amount)))) ".")}
     (for [[j view] seen]
       (scene frame at [j view] (placed j) (= j i)))
     (ruler frame (levels i) here)]))

(defn- controls [{:keys [at motion]} levels]
  (let [i (nearest at)]
    [:div.controls
     [:button.quiet {:type "button" :aria-label "Out one level" :disabled (<= at 0) :on {:click [:zoom/step :zoom -1]}} "−"]
     [:button.play {:type "button" :on {:click [:zoom/play :zoom]}}
      (cond motion "Pause" (>= at zoom/last-level) "Fly back up" :else "Fly in")]
     [:input {:type "range" :min 0 :max zoom/last-level :step 0.01 :value (str (round1 at)) :aria-label "Zoom level"
              :aria-valuetext (str (:name (levels i)) ", " (fmt/words-usd (:amount (levels i))))
              :on {:input [:zoom/scrub :zoom :event/value]}}]
     [:button.quiet {:type "button" :aria-label "In one level" :disabled (>= at zoom/last-level) :on {:click [:zoom/step :zoom 1]}} "+"]]))

(defn stage [state levels]
  (let [{:keys [at] :as z} (:zoom state)
        i    (nearest at)
        {:keys [name amount]} (levels i)
        fade (-> (- 2 (* 4 (abs (- at i)))) (max 0) (min 1))]
    [:div.stage
     [:div.stage-head {:style {:opacity (round1 fade)}}
      [:h2 name]
      [:p.worth (fmt/words-usd amount)]]
     [:div.picture (drawing z levels)]
     (controls z levels)]))

(def ^:private basis-text
  {:published "Published figure" :estimate "Our estimate from published figures"
   :example "Made-up example" :case "From the case you can edit"})

(defn- citation [sources]
  (when (seq sources)
    [:p.source "Source: "
     (interpose "; "
                (for [k sources :let [{:keys [label url read]} (get-in zoom/data [:sources k])]]
                  [:span {:replicant/key k} [:a {:href url} label]
                   (when (= :reported read) " (a second-hand report; we haven't read the original)")]))
     "."]))

(defn reading
  "The words that go with the level on screen."
  [state levels disclaimer case-bars]
  (let [i     (nearest (get-in state [:zoom :at]))
        {:level/keys [basis money note holder risk sources defense-in]} (get-in zoom/data [:levels i])
        {:keys [amount defense]} (levels i)
        {:syms [saved saved-share fee-cut]} (zoom/case-env state)]
    [:section.reading-level
     [:p.basis {:class (name basis)} (basis-text basis)]
     [:p money]
     [:p.risk-note [:strong "Risk sits with " holder ". "] risk]
     (when (= :case basis) case-bars)
     (when (and defense (pos? saved))
       [:p.echo "If " defense-in " fell by the same " [:strong (fmt/number :percent saved-share)]
        " as your case, that would be " [:strong (fmt/words-usd (* defense saved-share))] "."])
     ;; The same dollars are a saving to one side and lost revenue to the other.
     (when (and (#{:firm :lawyer :case} (:id (levels i))) (pos? saved))
       [:p.echo "On your case the insurer pays " [:strong (fmt/number :usd saved)] " less, "
        (fmt/number :percent saved-share) " of its bill. The firm bills the same amount less, and that's "
        [:strong (fmt/number :percent fee-cut)] " of its fees."])
     (when note [:p.source note])
     (citation sources)
     (when (some #{:naic} sources) [:p.source disclaimer])]))

(defn table
  "Every level in one table, for anyone who'd rather read than fly."
  [levels]
  [:div.scroll
   [:table.numbers.levels
    [:thead [:tr [:th "Level"] [:th "Amount"] [:th "Share of the level above"] [:th "Where it's from"]]]
    [:tbody
     (map-indexed
      (fn [i {:keys [id name amount]}]
        [:tr {:replicant/key id}
         [:td [:button.link {:type "button" :on {:click [:zoom/go :zoom i]}} name]]
         [:td (fmt/words-usd amount)]
         [:td (if (pos? i) (fmt/number :percent (/ amount (:amount (levels (dec i))))) "")]
         [:td (basis-text (get-in zoom/data [:levels i :level/basis]))]])
      levels)]]])
