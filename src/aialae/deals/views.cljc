(ns aialae.deals.views
  "The walkthrough at /deals/: one idea per step, with controls and a chart.
  Steps are data. `page` is a pure function of {:step :values :switches}."
  (:require [aialae.deals.chart :as chart]
            [aialae.deals.model :as model]
            [aialae.format :as fmt]))

(def steps
  [{:id :hourly :nav "Hourly" :title "By the hour, getting faster means getting paid less"
    :body "Say AI helps a firm finish a case early. On an hourly bill, the client saves on every hour. The firm's bill shrinks."
    :controls [:pace] :pace 0.8}
   {:id :flat :nav "Flat" :title "A flat fee rewards speed, and moves the risk"
    :body "Now the price is set before the work starts. The firm keeps what it saves. It also pays for every hour it runs over."
    :controls [:pace] :pace 2}
   {:id :shared :nav "Savings" :title "Splitting the savings can cancel the reward"
    :body "A shared fee gives both sides part of the gain. But an even split sounds fairer than it is. Try 50%, then 25%."
    :controls [:share :ai :idle?]}
   {:id :surprises :nav "Surprises" :title "Extra hours need their own rule"
    :body "If the client pays too much for extra hours, the firm profits when a case drags on. Too little, and one bad case can sink the deal. Aim for what the hour costs the firm, and only after something outside its control, such as a new party."
    :controls [:over-share :pace] :pace 2}
   {:id :payback :nav "Payback" :title "The firm needs time to earn back the AI"
    :body "Sooner or later the client will ask for a lower price. If that happens too soon, the firm never recovers what it spent. Agree on the date, and the new price, on day one."
    :controls [:term :volume :ai-cost :share]}
   {:id :year :nav "Risk" :title "One case is a bet. A year of cases is a business."
    :body "Few cases go to plan. Set how many go fast and how many go badly. The dot is the average case, and the bar runs from the best to the worst."
    :controls [:quick :bad :over-share]}
   {:id :client :nav "Client's test" :title "When does the client come out ahead?"
    :body "If the work got just as fast on an hourly bill, hourly would often cost the client less. The case for a new deal is that hourly gives the firm little reason to speed up. Nobody has measured by how much, so set your own guess."
    :controls [:effort :quick :share]}
   {:id :open :nav "Doubts" :title "What's still open"
    :body "These ideas came out of a debate between two AIs, Claude and ChatGPT. They agreed on the math. They didn't agree on everything, and some of it nobody knows."}
   {:id :decide :nav "Decide" :title "Which deal fits your cases?"
    :body "Answer six questions. The advice changes as you go."}])

(def step-by-id (into {} (map (juxt :id identity)) steps))

(def initial {:step :hourly :values model/defaults :switches model/all-yes})

;; --- What happens ---------------------------------------------------------------

(defn go
  "Opens a step. Steps about one case start with the case that makes the point."
  [walk id]
  (if-let [{:keys [pace]} (step-by-id id)]
    (cond-> (assoc walk :step id) pace (assoc-in [:values :pace] pace))
    walk))

(defn move [walk n]
  (let [ids (mapv :id steps)
        i   (+ n (.indexOf ids (:step walk)))]
    (go walk (get ids i))))

(defn set-value [walk id text]
  (let [{:keys [unit min max]} (model/input-by-id id)
        n (fmt/parse nil text)]
    (if (or (nil? n) (nil? unit)) walk (assoc-in walk [:values id] (clojure.core/max min (clojure.core/min max n))))))

(defn toggle
  "Idle hours and the \"can you fill them\" question are the same fact."
  [walk id]
  (let [walk (if (= :idle? id) walk (update-in walk [:switches id] not))]
    (if (#{:idle? :fill} id)
      (let [idle? (not (get-in walk [:values :idle?]))]
        (-> walk (assoc-in [:values :idle?] idle?) (assoc-in [:switches :fill] (not idle?))))
      walk)))

;; --- Words -----------------------------------------------------------------------

(defn- usd [x] (fmt/number :usd x))
(defn- pct [x] (fmt/number :percent x))
(defn- whole "To the nearest percent." [x] (/ (quot (+ (* 100 x) 0.5) 1) 100))
(defn- show [unit x]
  (case unit
    :years (str x (if (= 1 (long x)) " year" " years"))
    :count (str (long x))
    (fmt/number unit x)))
(defn- change [x]
  (cond (< -0.5 x 0.5) "comes out even" (pos? x) (str "gains " (usd x)) :else (str "loses " (usd (- x)))))

(defn- takeaway [{:keys [step values]}]
  (let [{:keys [pace planned share over-share rate cost idle? term ai effort] :as v} values
        firm #(change (model/firm-change v % pace))
        fast (- 1 ai)
        top  (model/break-even v)
        over-top (model/over-break-even v)]
    (case step
      :hourly (if (== 1 pace) "The case went to plan. Move the slider to see who gains when it doesn't."
                  (str "The case takes " (fmt/number :hours (* pace planned)) ", not " (fmt/number :hours planned) ". By the hour, the client pays "
                       (usd (model/client-pays v :hourly pace)) " and the firm " (firm :hourly) " compared with plan."))
      :flat (if (== 1 pace) "The case went to plan, so every deal pays the same."
                (str "At " (fmt/number :hours (* pace planned)) ", the client still pays " (usd (model/client-pays v :flat pace)) ". The firm " (firm :flat)
                     " compared with plan. By the hour, the firm " (firm :hourly) "."))
      :shared (let [gain (model/firm-change v :shared fast)]
                (cond idle? "If the saved hours sit idle, the firm's costs don't fall. No split pays it for saving time."
                      (< -0.5 gain 0.5) (str "At " (pct share) ", the firm gains nothing. It has no reason to buy the AI.")
                      :else (str "At " (pct share) ", the firm " (change gain) " on each faster case. The turning point is " (pct top)
                                 ": what an hour costs the firm, divided by its rate.")))
      :surprises (let [extra (- (* rate over-share) cost)]
                   (str "The client pays " (usd (* rate over-share)) " for each extra hour, and that hour costs the firm " (usd cost) ". "
                        (cond (< -0.5 extra 0.5) "The firm neither profits from trouble nor is ruined by it."
                              (pos? extra) (str "So the firm makes " (usd extra) " an hour when a case drags on.")
                              :else (str "So the firm loses " (usd (- extra)) " an hour. The even point is " (pct over-top) "."))))
      :payback (let [t (model/payback v :shared) f (model/payback v :flat)
                     said (fn [t] (if t (str "earns its money back in " (fmt/number :months (* 12 t))) "never earns its money back before the price resets"))]
                 (str "With a shared fee, the firm " (said t) ". With a flat fee, it " (said f) ". By the hour, every faster case costs it money."))
      :year (let [w (fn [d] (:low (model/outcomes #(model/firm-keeps v d %) (model/mix v 1))))]
              (str "On its worst case, the firm " (if (neg? (w :flat)) "loses " "keeps ") (usd (abs (w :flat))) " with a flat fee and "
                   (if (neg? (w :shared)) "loses " "keeps ") (usd (abs (w :shared))) " with a shared fee. This assumes every deal gets the work done equally fast."))
      :client (let [x (model/cheaper-below v :shared)
                    d (- (model/client-average v :hourly effort) (model/client-average v :shared 1))]
                (cond (nil? x) "With no faster cases, there are no savings to compare."
                      (<= x 0) "With these numbers, hourly costs the client less whatever you guess. Lower the bad cases or raise the client's share."
                      (>= x 1) "With these numbers, the shared fee costs the client less whatever you guess."
                      :else (str "The shared fee costs the client less if an hourly bill would deliver less than about " (pct (whole x)) " of the time savings. At your guess of " (pct effort)
                                 ", it " (if (neg? d) "costs " "saves ") (usd (abs d)) " a case.")))
      nil)))

;; --- Charts ------------------------------------------------------------------------

(defn charts
  "The step's charts as data: [{:kind :lines | :ranges ...} ...]."
  [{:keys [step values]}]
  (let [{:keys [pace planned ai effort share term] :as v} values
        by-pace (fn [side title f on?]
                  {:kind :lines :side side :title title :x0 0.4 :x1 2.5 :bends [1] :mark pace
                   :x-label "Hours the case takes" :x-ticks (for [x [0.5 1 1.5 2 2.5]] [x (str (long (* x planned)))])
                   :series (for [d model/deals] {:label (model/deal-names d) :f #(f v d %) :on? (= d on?)})})
        focus ({:hourly :hourly :flat :flat :surprises :shared} step)]
    (case step
      (:hourly :flat :surprises)
      [(by-pace :payer "Client pays" model/client-pays focus)
       (by-pace :firm "Firm keeps after its costs" model/firm-keeps focus)]
      :shared
      [{:kind :lines :side :both :title "Gain on each faster case" :x0 0 :x1 1 :mark share :x-label "Client's share of the savings"
        :x-ticks (for [x [0 0.25 0.5 0.75 1]] [x (pct x)])
        :series [{:label "Firm" :on? true :f #(model/firm-change (assoc v :share %) :shared (- 1 ai))}
                 {:label "Client" :f #(- (model/client-pays v :shared 1) (model/client-pays (assoc v :share %) :shared (- 1 ai)))}]}]
      :payback
      [{:kind :lines :side :firm :title "Firm's running total after buying the AI" :x0 0 :x1 6 :bends [term] :mark term :mark-label "Price resets"
        :x-label "Years" :x-ticks (for [x (range 7)] [x (str x)])
        :series (for [d model/deals] {:label (model/deal-names d) :f #(model/gain-after v d %) :on? (= d :shared)})}]
      :year
      (for [[side title f] [[:payer "Client pays per case" model/client-pays] [:firm "Firm keeps per case" model/firm-keeps]]]
        {:kind :ranges :side side :title title
         :rows (for [d model/deals] (assoc (model/outcomes #(f v d %) (model/mix v 1)) :label (model/deal-names d)))})
      :client
      [{:kind :lines :side :payer :title "Client pays, average case (scale doesn't start at $0)" :fit? true :x0 0 :x1 1 :mark effort :mark-label "Your guess"
        :x-label "Time savings an hourly bill still delivers" :x-ticks (for [x [0 0.25 0.5 0.75 1]] [x (pct x)])
        :series (for [d model/deals] {:label (model/deal-names d) :f #(model/client-average v d %) :on? (= d :shared)})}]
      [])))

(defn- draw [{:keys [kind] :as c}] (if (= :ranges kind) (chart/ranges c) (chart/lines c)))

(defn- numbers [{:keys [kind title series x-ticks x-label rows]}]
  [:div.scroll {:replicant/key title}
   [:table.numbers [:caption title]
    (if (= :ranges kind)
      (list [:thead [:tr [:th "Deal"] [:th "Lowest"] [:th "Average"] [:th "Highest"]]]
            [:tbody (for [{:keys [label low avg high]} rows]
                      [:tr {:replicant/key label} [:td label] [:td (usd low)] [:td (usd avg)] [:td (usd high)]])])
      (list [:thead [:tr [:th x-label] (for [{:keys [label]} series] [:th {:replicant/key label} label])]]
            [:tbody (for [[x text] x-ticks]
                      [:tr {:replicant/key text} [:td text] (for [{:keys [label f]} series] [:td {:replicant/key label} (usd (f x))])])]))]])

;; --- Controls ------------------------------------------------------------------------

(defn- slider [values id]
  (let [{:keys [label unit min max step]} (model/input-by-id id)
        dom-id (str "deal-" (name id))
        text   (if (= :pace id) (fmt/number :hours (* (:pace values) (:planned values))) (show unit (values id)))]
    [:div.control {:replicant/key id}
     [:label.slide {:for dom-id} label [:output {:for dom-id} text]]
     [:input.range {:id dom-id :type "range" :min (str min) :max (str max) :step (str step) :value (str (values id)) :aria-valuetext text
                    :on {:input [:walk/set id :event/value]}}]]))

(defn- yes-no [id ask yes? event]
  [:div.ask {:replicant/key id}
   [:p ask]
   [:div.scenes.yes-no {:role "group" :aria-label ask}
    (for [[label on?] [["Yes" true] ["No" false]]]
      [:button {:type "button" :replicant/key label :aria-pressed (str (= on? (boolean yes?)))
                :on (when (not= on? (boolean yes?)) {:click event})} label])]])

(defn- control [values id]
  (if (= :idle? id)
    (yes-no :idle? "Can the firm fill the hours it saves?" (not (:idle? values)) [:walk/toggle :idle?])
    (slider values id)))

;; --- The last two steps ---------------------------------------------------------------

(def ^:private florida "https://www.floridabar.org/etopinions/etopinion-98-2/")

(defn- open-questions []
  [:div.doubts
   [:section [:h3 "Where they differed"]
    [:p [:strong "Claude: "] "a flat price for each stage, with separate rules for savings and for outside events."]
    [:p [:strong "ChatGPT: "] "one price for a whole group of cases. Otherwise people will argue over what counts as an outside event, and the timesheets never go away."]]
   [:section [:h3 "The best argument against flat fees"]
    [:p "When six North Carolina counties moved court-appointed criminal lawyers from hourly to flat pay, hours fell about 11% and convictions rose about 11%, says "
     [:a {:href "https://andrewlee543.github.io/files/AndrewLee_JMP.pdf"} "a 2021 working paper"] "."]
    [:p "In South Carolina, hours fell 48% with no clear change in results, says "
     [:a {:href "https://tigerprints.clemson.edu/all_dissertations/1944"} "a 2017 dissertation"] "."]
    [:p.source "Read as summaries, not in full. Criminal defense isn't insurance defense, but the warning is fair."]]
   [:section [:h3 "What nobody has measured"]
    [:ul [:li "Whether flat fees change what insurers pay on claims. We found no study."]
     [:li "How much faster work gets when the firm keeps part of the savings."]
     [:li "What a saved hour is really worth to a defense firm."]]]])

(defn- decision [{:keys [switches values]}]
  (let [{:keys [why] :as choice} (model/choices (model/choose switches))
        x (model/cheaper-below values :shared)]
    [:div.decide
     [:div.asks
      (for [{:keys [id ask only-if]} model/switches :when (or (nil? only-if) (switches only-if))]
        (yes-no id ask (switches id) [:walk/toggle id]))]
     [:div.sheet.advice {:aria-live "polite"}
      [:h3 (:name choice)]
      [:p why]
      [:ul (for [n (:next choice)] [:li {:replicant/key n} n])]
      (when (= :blend (model/choose switches))
        [:p "With your numbers: keep the client's share of savings under " [:strong (pct (model/break-even values))] ", and pay about "
         [:strong (usd (min (:cost values) (:rate values)))] " for an extra hour."
         (when (and x (< 0 x 1)) (list " The client comes out ahead if hourly would deliver less than about " [:strong (pct (whole x))] " of the time savings."))])
      [:p.source "The " [:a {:href florida} "Florida Bar"] " says a set fee from an insurer isn't barred in itself, but the person being defended must be told. Other states differ. This is a way to think it through, not legal advice."]]]))

;; --- Page -------------------------------------------------------------------------------

(defn page [{:keys [step values] :as walk}]
  (let [{:keys [title body controls]} (step-by-id step)
        ids   (mapv :id steps)
        i     (.indexOf ids step)
        cs    (charts walk)]
    [:main.walk
     [:div.band.blue
      [:div.inner
       [:div.steps {:role "group" :aria-label "Steps"}
        (for [{:keys [id nav]} steps]
          [:button {:type "button" :replicant/key id :aria-current (when (= id step) "step") :on {:click [:walk/go id]}} nav])]
       [:div.idea
        [:div [:h1 title] [:p.lead body]]
        (when controls [:div.sheet.controls (for [id controls] (control values id))])]]]
     [:div.band.stage
      [:div.inner
       (when (seq cs)
         [:div.show {:class (when (= 1 (count cs)) "single")}
          [:p.takeaway {:aria-live "polite"} (takeaway walk)]
          [:div.plots (for [c cs] [:div {:replicant/key (:title c)} (draw c)])]])
       (case step :open (open-questions) :decide (decision walk) nil)
       [:div.turn
        [:button.quiet {:type "button" :disabled (zero? i) :on {:click [:walk/move -1]}} "Back"]
        (when (< i (dec (count steps)))
          [:button.quiet.forward {:type "button" :on {:click [:walk/move 1]}} "Next: " (:nav (steps (inc i)))])]
       (when (seq cs)
         [:details.math [:summary "See the numbers as a table"] (map numbers cs)])
       [:details.math
        [:summary "Use your own numbers"]
        [:div.controls.own-case (for [id [:planned :rate :cost]] (slider values id))]
        [:button.quiet {:type "button" :on {:click [:walk/reset]}} "Start over"]]
       [:p.source "All the starting numbers are made up. \"Firm keeps\" is after its costs. Only the payback step counts the price of the AI."
        (when-not (:idle? values) " It assumes saved hours go to other work.")]]]]))
