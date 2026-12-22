(ns aialae.zoom
  "The flight from the US economy to one billed hour. Everything here is pure.

  Four steps, each its own section:
    levels  what each level is worth and splits into
    layout  where its bands sit, in units of its own height
    camera  what a zoom position shows
    motion  how the position changes over time

  A band's height is its money, at one scale for the whole picture at any
  moment. So the next level is drawn inside this one at its true size, and
  flying to it is only a change of camera."
  (:require [aialae.catalog :as catalog]
            [aialae.engine :as engine]
            [aialae.expr :as expr]
            [aialae.format :as fmt]
            [aialae.jurisdiction :as jurisdiction]
            [clojure.edn :as edn]
            [clojure.string :as str]
            #?(:clj [clojure.java.io :as io]
               :cljs [shadow.resource :as rc])))

(def data
  (edn/read-string #?(:clj (slurp (io/resource "zoom/levels.edn"))
                      :cljs (rc/inline "zoom/levels.edn"))))

(def calc (catalog/by-id :zoom))
(def last-level (dec (count (:levels data))))
(def level-index (into {} (map-indexed (fn [i l] [(:level/id l) i])) (:levels data)))

;; --- Levels -----------------------------------------------------------------

(defn state-facts
  "The numbers worked out from the state data."
  [naic]
  (let [row     (fn [state line] (some #(when (= [state line] ((juxt :state :line) %)) %) (:rows naic)))
        dollars (fn [state line] (* 1000.0 (:premium-k (row state line))))
        defense (fn [state] (* 1000.0 (:amount-k (jurisdiction/defense-cost-in naic state :gl))))
        fl      (row "FL" :gl)]
    {'us-cmp (dollars "US" :cmp) 'us-wc (dollars "US" :wc)
     'us-gl (dollars "US" :gl) 'fl-gl (dollars "FL" :gl) 'ca-gl (dollars "CA" :gl)
     'ny-gl (dollars "NY" :gl) 'tx-gl (dollars "TX" :gl)
     'fl-losses (:losses fl)
     'us-defense (defense "US") 'fl-defense (defense "FL")
     'fl-adjusting (- (* (:lae fl) (dollars "FL" :gl)) (defense "FL"))}))

(def facts
  (merge (state-facts jurisdiction/naic)
         {'one-hour 1}
         (into {} (map (juxt :id :value)) (concat (:facts data) (:examples data)))))

(defn- drawable?
  "A picture needs a bill, and a task with a fee to fly into."
  [{:syms [defense tasks/fee]}]
  (and defense (pos? defense) (every? some? fee) (some pos? fee)))

(defn- with-names [env entry]
  (assoc env
         ::task-names (mapv 'tasks/name (get-in entry [:tables 'tasks]))
         ::cost-names (mapv 'costs/name (get-in entry [:tables 'costs]))))

(defn case-env
  "The case's numbers. While a field is half typed the newest entry that worked
  stands in, so the picture never falls apart under someone's cursor."
  [state]
  (some (fn [entry]
          (let [{:keys [env errors]} (engine/run calc entry)]
            (when (and (empty? errors) (drawable? env)) (with-names env entry))))
        (concat [(get-in state [:entries :zoom])]
                (rseq (get-in state [:past :zoom] []))
                [(engine/default-entry calc)])))

(defn- top-task
  "Index of the task that costs the most. The first one wins a tie."
  [{:syms [tasks/fee]}]
  (let [most (reduce max fee)] (first (keep-indexed #(when (= most %2) %1) fee))))

(defn- named [s fallback] (if (str/blank? s) fallback s))

(def ^:private most-parts 5)

(defn- case-lines
  "Every task and cost but the one we fly into, biggest first."
  [{:syms [tasks/fee costs/amount] ::keys [task-names cost-names] :as env}]
  (let [top (top-task env)]
    (->> (concat (keep-indexed (fn [i x] (when (not= i top) {:label (named (task-names i) "Task") :amount x})) fee)
                 (map (fn [n x] {:label (named n "Cost") :amount x}) cost-names amount))
         (filter (comp pos? :amount))
         (sort-by (comp - :amount))
         (take most-parts)
         vec)))

(defn- hour-lines [{:syms [tasks/billed tasks/checking tasks/fee rate] :as env}]
  (let [i     (top-task env)
        hour  (min rate (fee i))
        share (/ (double (checking i)) (billed i))]
    [{:label "The lawyer's own work" :amount (* hour (- 1 share)) :tone :money}
     {:label "Checking AI's work" :amount (* hour share) :tone :check}]))

(defn- parts [env spec]
  (case spec
    :case-lines (case-lines env)
    :hour-lines (hour-lines env)
    (mapv (fn [p] (update p :amount #(expr/evaluate env %))) spec)))

(defn levels
  "Every level with its numbers filled in. In :parts, the one marked :next? is
  the level below, and it always comes last."
  [case-numbers]
  (let [env     (merge facts case-numbers)
        amounts (mapv #(expr/evaluate env (:level/amount %)) (:levels data))]
    (vec (map-indexed
          (fn [i {:level/keys [id name defense inflow] rest-label :level/rest spec :level/parts}]
            (let [amount (amounts i)
                  below  (get amounts (inc i))
                  listed (filterv (comp pos? :amount) (parts env spec))
                  spent  (reduce + (or below 0) (map :amount listed))
                  left   (- amount spent)
                  crumb  (* 1e-9 amount)]
              {:id id
               :name (if (= :task id)
                       (named (get-in env [::task-names (top-task env)]) name)
                       name)
               :amount amount
               :defense (when defense (expr/evaluate env defense))
               :inflow (when (and inflow (< left (- crumb))) {:label inflow :amount (- left)})
               :parts (cond-> listed
                        (> left crumb) (conj {:label rest-label :amount left})
                        below (conj {:amount below :next? true}))}))
          (:levels data)))))

(defn name-next
  "Gives each :next? part the name of the level it leads to."
  [levels]
  (vec (map-indexed
        (fn [i level]
          (update level :parts (partial mapv #(cond-> % (:next? %) (assoc :label (:name (levels (inc i))))))))
        levels)))

(defn picture [state] (name-next (levels (case-env state))))

;; --- Layout -----------------------------------------------------------------
;; A level's trunk runs from y 0 to y 1 and enters at x 0. Its bands fan out and
;; end at x `reach`. The next level's trunk starts there, `share` times the size.

(def ^:private gap 0.1)

(defn- place [level below]
  (let [amount (:amount level)
        bands  (mapv #(assoc % :h (/ (double (:amount %)) amount)) (:parts level))
        share  (some #(when (:next? %) (:h %)) bands)
        ;; Room for the next level's own fan, which is wider than its trunk.
        over   (if share (* share (- (:top below))) 0)
        total  (reduce + (map :h bands))
        high   (+ total (* gap (dec (count bands))) over)
        middle (- 1 (/ total 2))
        placed (loop [[b & more] bands, from (- 1 total), to (- middle (/ high 2)), out []]
                 (if-not b
                   out
                   (let [to (if (:next? b) (+ to over) to)]
                     (recur more (+ from (:h b)) (+ to (:h b) gap) (conj out (assoc b :from from :to to))))))
        end    (reduce max 1 (map #(+ (:to %) (:h %)) placed))]
    (assoc level
           :bands placed
           :share share
           :next-y (some #(when (:next? %) (:to %)) placed)
           :top (reduce min 0 (map :to placed))
           :bottom (if share (max end (+ (:to (peek placed)) (* share (:bottom below)))) end))))

(defn layout
  "Places every level, smallest first, because each needs to know how far the one
  below it spreads."
  [levels]
  (vec (rseq (reduce (fn [done level] (conj done (place level (peek done)))) [] (rseq levels)))))

;; --- Camera -----------------------------------------------------------------
;; A view is {:scale s :x x :y y}: a point [px py] in a level's own units is at
;; x + s px, y + s py on screen.

(defn frame
  "Screen measures for a stage `w` by `h` pixels."
  [[w h]]
  (let [small? (< w 560)
        top    (if small? 78 104)
        room   (- h top (if small? 40 56))
        labels (if small? 196 250)
        space  (max 80 (- w labels))
        ;; The fan is as wide as the stage allows once the labels have their space.
        reach  (-> (/ space (/ room 1.65)) (max 0.8) (min 2.4))]
    {:w w :h h :top top :room room :small? small? :reach reach :widest (/ space reach)}))

(defn home
  "The view that shows one level whole. A level with few bands could be drawn
  taller, but its fan would then run off the right side."
  [{:keys [top room widest]} {level-top :top :keys [bottom]}]
  (let [tall  (- bottom level-top)
        scale (min widest (/ room tall))
        spare (- room (* scale tall))]
    {:scale scale :x 0.0 :y (- (+ top (/ spare 2)) (* scale level-top))}))

(defn view-below
  "The same view, in the units of the level below."
  [{:keys [reach]} {:keys [share next-y]} {:keys [scale x y]}]
  {:scale (* scale share) :x (+ x (* scale reach)) :y (+ y (* scale next-y))})

(defn view-above
  [{:keys [reach]} {:keys [share next-y]} {:keys [scale x y]}]
  (let [s (/ scale share)]
    {:scale s :x (- x (* s reach)) :y (- y (* s next-y))}))

(defn between
  "Flies from view `a` to view `b`: the scale changes by the same factor in each
  moment, and one point of the picture stays still the whole way."
  [a b t]
  (let [ratio (/ (:scale b) (:scale a))
        scale (* (:scale a) (Math/pow ratio t))
        part  (if (< (abs (- ratio 1)) 1e-6) t (/ (- scale (:scale a)) (- (:scale b) (:scale a))))
        mix   (fn [k] (+ (k a) (* part (- (k b) (k a)))))]
    {:scale scale :x (mix :x) :y (mix :y)}))

(defn views
  "What to draw at zoom position `at`: [[level-index view] ...], outermost first.
  Position 3 shows level 3 whole, and 3.5 is halfway down to level 4. Working
  in the nearest level's units keeps eleven powers of ten away from rounding."
  [frame placed at]
  (let [i     (min (int (Math/floor at)) (dec (count placed)))
        here  (placed i)
        start (home frame here)
        view  (if-let [below (get placed (inc i))]
                (between start (view-above frame here (home frame below)) (- at i))
                start)]
    (concat (when (pos? i) [[(dec i) (view-above frame (placed (dec i)) view)]])
            (->> [i view]
                 (iterate (fn [[j v]] (when (get placed (inc j)) [(inc j) (view-below frame (placed j) v)])))
                 (take-while some?)
                 (take 4)))))

(defn scale-bar
  "The largest power of ten that fits in `most` pixels: {:power n :px height}."
  [dollars-per-px most]
  (let [n (int (Math/floor (+ 1e-9 (/ (Math/log (* most dollars-per-px)) (Math/log 10)))))]
    {:power n :px (/ (Math/pow 10 n) dollars-per-px)}))

;; --- Motion -----------------------------------------------------------------
;; A motion is {:from :to :elapsed :kind}. :jump goes straight there. :film stops
;; at each level on the way, long enough to read its name.

(def ^:private jump-ms 1100)
(def ^:private leg-ms 3000)
(def ^:private travel-ms 1900)

(defn- ease [t] (let [t (-> t (max 0.0) (min 1.0))] (* t t (- 3 (* 2 t)))))

(defn- length [{:keys [from to kind]}]
  (if (= :film kind) (* leg-ms (abs (- to from))) (* jump-ms (max 1 (min 3 (abs (- to from)))))))

(defn position
  "Where a motion has got to."
  [{:keys [from to elapsed kind] :as motion}]
  (let [way (if (< to from) -1 1)]
    (cond
      (>= elapsed (length motion)) to
      (= :film kind) (let [leg (Math/floor (/ elapsed leg-ms))
                           t   (ease (/ (- elapsed (* leg leg-ms)) travel-ms))]
                       (-> (+ from (* way (+ leg t))) (max (min from to)) (min (max from to))))
      :else (+ from (* (- to from) (ease (/ (double elapsed) (length motion))))))))

(def initial {:at 0 :size [760 560]})

(defn- hold [n] (-> n (max 0) (min last-level)))

(defn- go [zoom to kind]
  (let [to (hold to)]
    (if (== to (:at zoom))
      (dissoc zoom :motion)
      (assoc zoom :motion {:from (:at zoom) :to to :elapsed 0 :kind kind}))))

(defn handle
  "Next value of the state's :zoom after one of its events."
  [{:keys [at motion] :as zoom} event arg]
  (case event
    :zoom/go    (go zoom arg :jump)
    :zoom/step  (go zoom (let [base (:to motion at)]
                           (if (pos? arg) (inc (Math/floor base)) (dec (Math/ceil base)))) :jump)
    :zoom/play  (cond motion               (dissoc zoom :motion)
                      (>= at last-level)   (go zoom 0 :film)
                      :else                (go zoom last-level :film))
    :zoom/scrub (if-let [n (fmt/parse :count arg)]
                  (-> zoom (assoc :at (hold n)) (dissoc :motion))
                  zoom)
    :zoom/size  (assoc zoom :size arg)
    :zoom/tick  (if motion
                  (let [motion (update motion :elapsed + arg)
                        at     (position motion)]
                    (if (>= (:elapsed motion) (length motion))
                      (-> zoom (assoc :at (:to motion)) (dissoc :motion))
                      (assoc zoom :at at :motion motion)))
                  zoom)))

(defn show-case
  "Someone edited the case. If the picture is too far out to show it, fly there."
  [zoom]
  (let [case-level (level-index :case)]
    (if (< (get-in zoom [:motion :to] (:at zoom)) (- case-level 0.5)) (go zoom case-level :jump) zoom)))
