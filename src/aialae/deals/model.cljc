(ns aialae.deals.model
  "The math and the decisions behind the walkthrough at /deals/. All pure.

  `v` is a map of input id to number, like `defaults`. For the same case the
  answers match the `fee-deal` calculator on the front page; a test holds the
  two together. The one addition is `:idle?`, for hours saved but not refilled.")

(def inputs
  "Every control, as data. Percentages are fractions."
  [{:id :pace :label "How long this case really takes" :unit :percent :min 0.4 :max 2.5 :step 0.05 :default 0.8}
   {:id :ai :label "Time AI saves on a normal case" :unit :percent :min 0.05 :max 0.5 :step 0.05 :default 0.2}
   {:id :share :label "Client's share of the savings" :unit :percent :min 0 :max 1 :step 0.05 :default 0.25}
   {:id :over-share :label "Client's share of extra hours" :unit :percent :min 0 :max 1 :step 0.05 :default 0.5}
   {:id :term :label "Years before the price resets" :unit :years :min 1 :max 5 :step 1 :default 3}
   {:id :volume :label "Cases a year that AI speeds up" :unit :count :min 5 :max 200 :step 5 :default 30}
   {:id :ai-cost :label "What the AI costs, with training" :unit :usd :min 0 :max 200000 :step 5000 :default 60000}
   {:id :quick :label "Cases that AI speeds up" :unit :percent :min 0 :max 0.6 :step 0.05 :default 0.5}
   {:id :bad :label "Cases that take twice as long" :unit :percent :min 0 :max 0.4 :step 0.05 :default 0.1}
   {:id :effort :label "Time savings you'd still get on an hourly bill" :unit :percent :min 0 :max 1 :step 0.05 :default 0.5}
   {:id :planned :label "Hours in a normal case" :unit :hours :min 10 :max 500 :step 10 :default 100}
   {:id :rate :label "Hourly rate" :unit :usd-per-hour :min 100 :max 600 :step 10 :default 200}
   {:id :cost :label "What an hour costs the firm" :unit :usd-per-hour :min 0 :max 400 :step 10 :default 100}])

(def input-by-id (into {} (map (juxt :id identity)) inputs))
(def defaults (into {:idle? false} (map (juxt :id :default)) inputs))

(def deals [:hourly :flat :shared])
(def deal-names {:hourly "Hourly" :flat "Flat fee" :shared "Shared fee"})

;; --- One case ----------------------------------------------------------------

(defn client-pays [{:keys [planned rate share over-share]} deal pace]
  (let [plan   (* planned rate)
        change (* planned rate (- pace 1))]
    (case deal
      :hourly (+ plan change)
      :flat   plan
      :shared (+ plan (* change (if (neg? change) share over-share))))))

(defn firm-cost
  "Hours saved only lower the firm's cost if other work fills them."
  [{:keys [planned cost idle?]} pace]
  (* planned cost (if idle? (max 1 pace) pace)))

(defn firm-keeps [v deal pace]
  (- (client-pays v deal pace) (firm-cost v pace)))

(defn firm-change
  "Against a case that goes to plan."
  [v deal pace]
  (- (firm-keeps v deal pace) (firm-keeps v deal 1)))

(defn break-even
  "The client's share at which the shared fee stops paying the firm to save
  time. The same share is where extra hours stop costing the firm money."
  [{:keys [rate cost idle?]}]
  (if idle? 0 (min 1 (/ cost rate))))

(defn over-break-even [{:keys [rate cost]}] (min 1 (/ cost rate)))

;; --- Paying for the AI ---------------------------------------------------------

(defn yearly-gain [{:keys [volume ai] :as v} deal]
  (* volume (firm-change v deal (- 1 ai))))

(defn gain-after
  "The firm's running total after `t` years. When the price resets, the client
  takes all the savings and the firm is back to its old profit. An hourly bill
  has no agreed price to reset."
  [{:keys [ai-cost term] :as v} deal t]
  (- (* (yearly-gain v deal) (if (= :hourly deal) t (min t term))) ai-cost))

(defn payback
  "Years until the firm has its money back, or nil if the price resets first."
  [{:keys [ai-cost term] :as v} deal]
  (let [gain (yearly-gain v deal)]
    (when (pos? gain)
      (let [t (/ ai-cost gain)]
        (when (<= t term) t)))))

;; --- A year of cases -------------------------------------------------------------

(defn mix
  "[[share-of-cases pace] ...], with `speed` of the AI savings showing up."
  [{:keys [quick bad ai]} speed]
  [[quick (- 1 (* ai speed))] [(- 1 quick bad) 1] [bad 2]])

(defn average [f cases] (reduce + (map (fn [[p pace]] (* p (f pace))) cases)))

(defn outcomes
  "{:low :avg :high} of `f` over the cases that can happen."
  [f cases]
  (let [ys (for [[p pace] cases :when (> p 1e-9)] (f pace))]
    {:low (apply min ys) :avg (average f cases) :high (apply max ys)}))

(defn client-average
  "What the client pays for an average case. `effort` is the part of the AI
  savings that an hourly bill still delivers. The other deals get all of it."
  [v deal effort]
  (average #(client-pays v deal %) (mix v (if (= :hourly deal) effort 1))))

(defn cheaper-below
  "The client pays less with `deal` than by the hour if hourly billing delivers
  less than this part of the time savings. nil when effort makes no difference."
  [v deal]
  (let [none (client-average v :hourly 0)
        all  (client-average v :hourly 1)]
    (when (> none all)
      (/ (- none (client-average v deal 1)) (- none all)))))

;; --- The decision ----------------------------------------------------------------

(def switches
  [{:id :allowed :ask "Is it allowed where you are, and will the person being defended be told?"}
   {:id :repeat :ask "Do you both see this kind of case often?"}
   {:id :quality :ask "Can the client check the work, not just the price?"}
   {:id :fill :ask "Can the firm fill the hours it saves with other work?"}
   {:id :shock :ask "Could an outside event make a case much bigger?"}
   {:id :triggers :ask "Can you agree in writing which events count?" :only-if :shock}])

(def all-yes (zipmap (map :id switches) (repeat true)))

(def choices
  {:stop    {:name "Not yet" :why "Get the rules checked and the disclosure written first. No price is worth an ethics problem."
             :next ["Have a lawyer check your state's rules on set fees from insurers." "Write the notice to the person being defended."]}
   :hourly  {:name "Stay hourly, with a budget" :why "Neither side can price a case it hasn't seen before. An hourly bill bends when the work does."
             :next ["Agree on a budget for each stage." "Look again once you've closed about 20 similar cases."]}
   :quality {:name "Stay hourly until you can check the work" :why "A flat price rewards doing less. Without a check on quality, the client can't tell saving from skimping."
             :next ["Have an independent lawyer review a random sample of files." "Track results and reopened cases, not only speed."]}
   :fill    {:name "Fill the hours first" :why "If saved hours sit idle, the firm's costs don't fall. No fee deal can pay it for saving them."
             :next ["Line up more cases from this client as part of the deal." "Then price it as a flat or shared fee."]}
   :group   {:name "One price for a group of cases" :why "If you can't agree on what counts as a surprise, don't argue about it case by case. Let the many ordinary cases carry the few big ones."
             :next ["Set limits on how many cases and what kind." "Agree on a date to look at the price again."]}
   :flat    {:name "Flat fee by stage" :why "The work is familiar and nothing outside is likely to blow it up. The firm keeps what it saves and can live with the risk."
             :next ["Price trial separately." "Agree now on when the price resets, and by how much."]}
   :blend   {:name "Flat fee by stage, with rules for savings and surprises" :why "The firm has a reason to be quick, the client shares in it, and an outside event doesn't sink either side."
             :next ["Keep the client's share of savings low enough to reward the firm." "Pay extra hours at about what they cost the firm, and only after an event on the list." "Agree now on when the price resets, and by how much."]}})

(defn choose
  "Switches -> a key of `choices`. The first rule that applies wins."
  [{:keys [allowed repeat quality fill shock triggers]}]
  (cond
    (not allowed)             :stop
    (not repeat)              :hourly
    (not quality)             :quality
    (not fill)                :fill
    (not shock)               :flat
    (not triggers)            :group
    :else                     :blend))
