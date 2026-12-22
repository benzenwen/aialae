(ns aialae.views
  "Pages as hiccup. Everything here is a pure function of `ctx` and state, and
  the same functions build the static HTML and run in the browser. Event
  handlers are data, carried out by `aialae.state/handle`.

  `ctx` is {:mode :site | :preview}. The preview puts every page in one HTML
  file, so its links are hashes instead of paths."
  (:require [aialae.catalog :as catalog]
            [aialae.content :as content]
            [aialae.engine :as engine]
            [aialae.expr :as expr]
            [aialae.format :as fmt]
            [aialae.jurisdiction :as jurisdiction]
            [aialae.zoom :as zoom]
            [aialae.zoom.view :as zoom-view]
            [clojure.string :as str]
            [clojure.walk :as walk]))

(def repo-url "https://github.com/benzenwen/aialae")

(def line-names {:wc "Workers' comp" :gl "General liability" :cd "Construction defect"})

;; --- Pages and links --------------------------------------------------------

(def reading-pages
  [{:id :where-it-lands :nav "Where it lands" :doc content/where-it-lands}
   {:id :workers-comp :nav "Workers' comp" :doc content/workers-comp}
   {:id :general-liability :nav "General liability" :doc content/general-liability}
   {:id :construction-defect :nav "Construction defect" :doc content/construction-defect}
   {:id :method :nav "Method" :doc content/method}])

(def state-pages
  "One page per state, all listed in the States menu. Add a state here."
  [{:id :florida :nav "Florida" :doc content/florida}])

(def ^:private state-page? (set (map :id state-pages)))

(def pages
  "Every page: its id, path, title and the description search engines show."
  (vec (concat
        [{:id :home :path "/" :title "AIALAE: what AI does to defense cost"
          :description "Free calculators and plain-language notes on how AI changes allocated loss adjustment expense in workers' comp, general liability and construction defect."}]
        (for [{:calc/keys [id title question]} catalog/calculators]
          {:id id :path (str "/calculators/" (name id) "/") :title title :description question})
        [{:id :zoom :path "/zoom/" :title (:calc/title zoom/calc) :description (:calc/question zoom/calc)}
         {:id :rules :path "/rules/" :title "Rules and evidence"
          :description "The laws, ethics opinions, carrier rules and studies that shape AI and defense cost, each with its source."}]
        (for [{:keys [id doc]} reading-pages]
          {:id id :path (str "/" (name id) "/") :title (:title doc) :description (:intro doc)})
        (for [{:keys [id doc]} state-pages]
          {:id id :path (str "/states/" (name id) "/") :title (:title doc) :description (:intro doc)}))))

(def page-by-id (into {} (map (juxt :id identity)) pages))

(defn href [{:keys [mode]} page-id]
  (if (= :preview mode)
    (str "#" (name page-id))
    (:path (page-by-id page-id))))

(defn- link [ctx page-id text]
  [:a {:href (href ctx page-id)} text])

(defn- resolve-links [ctx hiccup]
  (walk/postwalk (fn [x]
                   (if (and (vector? x) (= :page/link (first x)))
                     (link ctx (second x) (nth x 2))
                     x))
                 hiccup))

;; --- Inputs -----------------------------------------------------------------

(def ^:private adornments
  {:usd ["$" nil] :usd-per-hour ["$" "/ hour"] :usd-per-month ["$" "/ month"]
   :percent [nil "%"] :hours [nil "hours"] :months [nil "months"]})

(defn- number-box [{:keys [unit value error id label on-input compact?]}]
  (let [[before after] (adornments unit)]
    [:span.box {:class (when error "bad")}
     (when before [:span.unit before])
     [:input (cond-> {:id id :type "text" :inputmode "decimal" :autocomplete "off"
                      :value value :on {:input on-input}}
               label (assoc :aria-label label)
               error (assoc :aria-invalid "true" :aria-describedby (str id "-error")))]
     (when (and after (not (and compact? (not= :percent unit)))) [:span.unit after])]))

(defn- error-line [id error]
  (when error [:span.error {:id (str id "-error")} error]))

(defn- input-field [calc entry errors {:keys [id label unit hint]}]
  (let [dom-id (str "in-" id)
        error  (errors [id])]
    [:div.field {:replicant/key dom-id}
     [:label {:for dom-id} label]
     (number-box {:unit unit :id dom-id :value (get-in entry [:inputs id]) :error error
                  :on-input [:input/set (:calc/id calc) id :event/value]})
     (error-line dom-id error)
     (when hint [:p.hint hint])]))

(defn- table-editor [calc entry errors {:keys [id label columns add-label]}]
  (let [calc-id (:calc/id calc)
        rows    (get-in entry [:tables id])]
    [:fieldset.table-editor {:replicant/key (str id)}
     [:legend label]
     [:div.rows {:style {"--columns" (str "minmax(0,2.4fr)" (str/join (repeat (dec (count columns)) " minmax(0,1fr)")) " 44px")}}
      [:div.row.head {:aria-hidden "true"}
       (for [{:keys [id label]} columns] [:span {:replicant/key (str id)} label])]
      (map-indexed
       (fn [i row]
         [:div.row {:replicant/key i}
          (for [{col :id :keys [label unit]} columns
                :let [dom-id (str "cell-" (namespace col) "-" (name col) "-" i)
                      error  (errors [id i col])
                      change [:cell/set calc-id id i col :event/value]
                      name*  (str label ", row " (inc i))]]
            [:div.cell {:replicant/key dom-id :class (when-not unit "wide")}
             [:span.cell-label {:aria-hidden "true"} label]
             (if unit
               (number-box {:unit unit :id dom-id :label name* :value (get row col) :error error
                            :on-input change :compact? true})
               [:span.box [:input {:id dom-id :type "text" :aria-label name* :maxlength 80
                                   :value (get row col) :on {:input change}}]])
             (error-line dom-id error)])
          [:button.remove {:type "button" :aria-label (str "Remove row " (inc i))
                           :on {:click [:row/remove calc-id id i]}} "×"]])
       rows)]
     [:button.quiet {:type "button" :on {:click [:row/add calc-id id]}} add-label]]))

;; --- Results ----------------------------------------------------------------

(defn- say [names env parts]
  (for [part parts]
    (if (symbol? part)
      [:strong (fmt/number (:unit (names part)) (env part))]
      part)))

(defn- bars [names env title groups]
  (let [values (keep #(env (:id %)) (mapcat :bars groups))
        low    (reduce min 0 values)
        span   (- (reduce max 0 values) low)
        pct    #(if (pos? span) (* 100.0 (/ % span)) 0)]
    [:figure.bars
     [:figcaption title]
     (for [{group :label bars :bars} groups]
       [:div.group {:replicant/key group}
        [:div.group-label group]
        (for [{:keys [label id tone]} bars
              :let [v (env id)]]
          [:div.bar {:replicant/key (str id)}
           [:span.bar-label label]
           [:span.track
            (when v
              [:span.fill {:class (name tone)
                           :style {:left (str (pct (- (min v 0) low)) "%")
                                   :width (str (pct (abs v)) "%")}}])
            [:span.zero {:style {:left (str (pct (- low)) "%")}}]]
           [:span.bar-value (fmt/number (:unit (names id)) v)]])])]))

(defn- figures [names env ids]
  [:dl.figures
   (for [id ids :let [{:keys [label unit]} (names id)]]
     [:div {:replicant/key (str id)} [:dt label] [:dd (fmt/number unit (env id))]])])

(defn- row-results [{:calc/keys [tables row-results]} names env entry]
  (for [{:keys [id label columns]} tables
        :let [shown (get row-results id)]
        :when shown
        :let [name-id (:id (first columns))]]
    [:div.scroll {:replicant/key (str id)}
     [:table.numbers
      [:caption label]
      [:thead [:tr [:th (:label (first columns))]
               (for [c shown] [:th {:replicant/key (str c)} (:label (names c))])]]
      [:tbody
       (map-indexed
        (fn [i row]
          [:tr {:replicant/key i}
           [:td (let [n (get row name-id)] (if (str/blank? n) (str "Row " (inc i)) n))]
           (for [c shown]
             [:td {:replicant/key (str c)} (fmt/number (:unit (names c)) (nth (env c) i nil))])])
        (get-in entry [:tables id]))]]]))

(defn- math [{:calc/keys [formulas]} names env]
  (let [lower  (fn [s] (if (re-find #"^(AI|UTBMS|ABA)\b" s) s (str (str/lower-case (subs s 0 1)) (subs s 1))))
        plain  (fn [x] (if (symbol? x) (lower (:label (names x))) (str x)))
        filled (fn [x]
                 (let [s (if (symbol? x) (fmt/number (:unit (names x)) (env x)) (str x))]
                   (if (str/starts-with? s "−") (str "(" s ")") s)))]
    [:details.math
     [:summary "Show the math"]
     [:p "Lines are numbered so you can point at the one you disagree with."]
     [:ol.pleading
      (for [{:keys [id label unit expr]} (engine/formula-order formulas)]
        [:li {:replicant/key (str id)}
         [:span [:strong label] " = " (expr/infix plain expr)]
         (if (or (expr/table-of id) (some expr/table-of (expr/references expr)))
           (when-not (expr/table-of id) [:span.filled "= " (fmt/number unit (env id))])
           [:span.filled "= " (expr/infix filled expr) " = " (fmt/number unit (env id))])])]]))

(defn- sensitivity [{:calc/keys [watch] :as calc} names env]
  (let [movers (take 5 (engine/sensitivity calc env))
        {:keys [label unit]} (names watch)]
    (when (> (count movers) 2)
      [:section.movers
       [:h2 "What moves the answer most"]
       [:p label " is " [:strong (fmt/number unit (env watch))]
        ". This is what it becomes if one input alone is 20% lower or 20% higher."]
       [:div.scroll
        [:table.numbers
         [:thead [:tr [:th "Input"] [:th "20% lower"] [:th "20% higher"]]]
         [:tbody
          (for [{:keys [id label down up]} movers]
            [:tr {:replicant/key (str id)}
             [:td label] [:td (fmt/number unit down)] [:td (fmt/number unit up)]])]]]])))

(defn- conclusion-line [calc names env errors]
  [:p.conclusion {:aria-live "polite"}
   (if-let [parts (engine/conclusion calc env)]
     (say names env parts)
     (if (seq errors)
       "Fix the marked fields to see a result."
       "There isn't enough here to work out a result yet."))])

(defn- toolbar [ctx {:calc/keys [id presets]} state]
  [:div.toolbar
   (map-indexed (fn [i {:keys [label]}]
                  [:button.quiet {:replicant/key label :type "button" :on {:click [:preset/apply id i]}} label])
                presets)
   [:button.quiet {:type "button" :disabled (empty? (get-in state [:past id])) :on {:click [:entry/undo id]}} "Undo"]
   [:button.quiet {:type "button" :on {:click [:entry/reset id]}} "Start over"]
   [:button.quiet {:type "button" :on {:click [:summary/copy id]}} "Copy result"]
   ;; The preview's address bar can't carry a filled-in link.
   (when (= :site (:mode ctx))
     [:button.quiet {:type "button" :on {:click [:link/copy id]}} "Copy link"])
   [:span.notice {:role "status"} (:notice state)]])

(defn- calculator-page [ctx {:calc/keys [id title question intro inputs tables cautions lines] :as calc} state]
  (let [entry  (get-in state [:entries id])
        {:keys [env errors]} (engine/run calc entry)
        names  (engine/labels calc)]
    [:main.calculator
     [:div.band.blue
      [:div.inner
       [:h1 title]
       [:p.lead question]
       (conclusion-line calc names env errors)]]
     [:div.band
      [:div.inner
       [:p.intro intro]
       (toolbar ctx calc state)
       [:div {:class (if (seq tables) "stacked" "bench")}
        [:form.inputs {:on {:submit [:form/ignore id]}}
         (when (seq inputs)
           [:div.fields (for [spec inputs] (input-field calc entry errors spec))])
         (for [table tables] (table-editor calc entry errors table))]
        [:div.results
         (figures names env (:calc/figures calc))
         (when (seq (:calc/bars calc)) (bars names env (:calc/bars-title calc) (:calc/bars calc)))
         (row-results calc names env entry)]]
       (math calc names env)
       [:div.after
        (sensitivity calc names env)
        [:section.cautions
         [:h2 "Before you rely on this"]
         [:ul (for [c cautions] [:li {:replicant/key c} c])
          [:li "The starting numbers are made up. Replace them with yours."]]
         [:p "Useful for: " (str/join ", " (map line-names (filter lines [:wc :gl :cd]))) "."]]]]]]))

;; --- The zoom ---------------------------------------------------------------

(defn- zoom-page [ctx {:calc/keys [id title question intro inputs tables cautions] :as calc} state]
  (let [entry  (get-in state [:entries id])
        {:keys [env errors]} (engine/run calc entry)
        names  (engine/labels calc)
        levels (zoom/picture state)]
    [:main.zoom
     [:div.band.blue [:div.inner [:h1 title] [:p.lead question]]]
     [:div.inner.zoom-bench
      (zoom-view/stage state levels)
      [:div.zoom-side
       (zoom-view/reading state levels (:disclaimer jurisdiction/naic)
                          (bars names env (:calc/bars-title calc) (:calc/bars calc)))
       [:section.zoom-case
        [:h2 "Change the case"]
        [:p intro]
        (conclusion-line calc names env errors)
        (when (seq errors) [:p.source "The picture shows the last numbers that worked."])
        (toolbar ctx calc state)
        [:form.inputs {:on {:submit [:form/ignore id]}}
         [:div.fields (for [spec inputs] (input-field calc entry errors spec))]
         (for [table tables] (table-editor calc entry errors table))]]]]
     [:div.band.lines
      [:div.inner
       [:h2 "Every level"]
       [:p "In the picture, a band's height is its money, and at any moment everything is drawn to one scale. The dashed line shows which way risk travels. Its thickness means nothing."]
       (zoom-view/table levels)
       (math calc names env)
       [:section.cautions.after-math
        [:h2 "Before you rely on this"]
        [:ul (for [c cautions] [:li {:replicant/key c} c])]]
       [:p.source "The idea comes from " [:em "Powers of Ten"] ", the 1977 film by Charles and Ray Eames, narrated by Philip Morrison."]]]]))

;; --- Reading pages ----------------------------------------------------------

(defn- calculators-for [ctx line]
  [:ul.calc-list
   (for [{:calc/keys [id title question lines]} catalog/calculators
         :when (or (nil? line) (lines line))]
     [:li {:replicant/key (name id)}
      [:a {:href (href ctx id)} [:strong title] [:span question]]])])

(defn- reading-page [ctx {:keys [title intro line sections]}]
  [:main
   [:div.band.blue [:div.inner [:h1 title] [:p.lead intro]]]
   [:div.band
    [:div.inner
     [:article.reading (resolve-links ctx (seq sections))]
     (when line
       [:section [:h2 "Calculators for this line"] (calculators-for ctx line)])]]])

;; --- Sourced entries --------------------------------------------------------

(def ^:private kind-names
  {:law "Law" :ethics "Ethics opinion" :carrier "Carrier rule" :court "Case"
   :standard "Standard" :data "Evidence"})

(def ^:private draft-note
  [:p.draft [:strong "These are drafts."] " No attorney has reviewed them. Each one says whether we read the source itself or only reports about it. Follow the source before you rely on it."])

(defn- entry
  "One sourced entry. `facts` go down the side, the first one in bold."
  [{:keys [id facts title says so-what source read checked]}]
  [:article.rule {:id id :replicant/key id}
   [:div.facts [:strong (first facts)] (for [f (rest facts)] [:span {:replicant/key f} f])]
   [:div
    [:h2 title]
    [:p says]
    [:p.so-what [:strong "For defense cost: "] so-what]
    [:p.source "Source: " [:a {:href (:url source)} (:label source)] ". "
     (if (= :primary read) "We read the source." "We've read only reports or excerpts.")
     " Checked " checked "."]]])

(defn- rule-entry [{:rule/keys [id title kind where when says so-what source checked read]}]
  (entry {:id (str "rule-" (name id)) :facts [(kind-names kind) where when]
          :title title :says says :so-what so-what :source source :read read :checked checked}))

(defn- law-entry [{:law/keys [id lines title when says so-what source checked read]}]
  (entry {:id (str "law-" (name id)) :facts [(str/join ", " (map line-names (filter lines [:wc :gl :cd]))) when]
          :title title :says says :so-what so-what :source source :read read :checked checked}))

(defn- rules-page [ctx]
  [:main
   [:div.band.blue
    [:div.inner
     [:h1 "Rules and evidence"]
     [:p.lead "What has been decided, what has been measured, and what each one means for the defense bill."]]]
   [:div.band
    [:div.inner
     draft-note
     [:p "Rules on who pays for a defense in Florida are on " (link ctx :florida "the Florida page") "."]
     (map rule-entry catalog/rules)]]])

(defn- figure-row [[what amount counts source]]
  [:tr {:replicant/key what}
   [:td what] [:td [:strong amount]]
   [:td counts " " [:a {:href (:url source)} (:label source)] "."]])

(defn- florida-costs
  "Florida's numbers. Every amount comes from the state data, none from prose."
  []
  (let [figure  (into {} (map (juxt :figure/id identity)) jurisdiction/figures)
        row     (fn [id what]
                  (let [{:figure/keys [value unit caution source period]} (figure id)]
                    [(str what ", " period) (fmt/number unit value) caution source]))
        naic    jurisdiction/naic
        gl      (:of-losses (jurisdiction/defense-cost-in naic "FL" :gl))]
    [:div.scroll
     [:table.reading
      [:thead [:tr [:th "What"] [:th "Amount"] [:th "Read this first"]]]
      [:tbody
       (map figure-row
            [(row :fl-wc-defense-fees "Workers' comp defense lawyers' fees")
             (row :fl-wc-claimant-fees "Workers' comp claimants' lawyers' fees")
             (row :fl-wc-dcc "Workers' comp defense cost against losses")
             [(str "General liability defense cost against losses, " (:year naic))
              (str "About " (fmt/number :percent (/ (Math/round (* 100.0 gl)) 100.0)))
              (str "Our estimate, and the least certain number here. The line also holds umbrella, D&O, E&O and cyber. " (:disclaimer naic))
              (:source naic)]])]]]))

(defn- florida-page [ctx {:keys [title intro sections more]}]
  [:main
   [:div.band.blue [:div.inner [:h1 title] [:p.lead intro]]]
   [:div.band
    [:div.inner
     [:article.reading
      [:section [:h2 "What defense costs here"] (florida-costs)]
      (resolve-links ctx (seq sections))]]]
   [:div.band.lines
    [:div.inner
     [:section
      [:h2 "The rules behind the bill"]
      draft-note
      (map law-entry (filter #(= "FL" (:law/state %)) jurisdiction/laws))]]]
   [:div.band [:div.inner [:article.reading (resolve-links ctx (seq more))]]]])

(defn- home-page [ctx state]
  (let [calc    (catalog/by-id :savings-split)
        id      (:calc/id calc)
        entry   (get-in state [:entries id])
        {:keys [env errors]} (engine/run calc entry)
        names   (engine/labels calc)
        shown   '#{hours rate cut review}]
    [:main.home
     [:div.band.blue
      [:div.inner.hero
       [:div
        [:h1 "AI will cut defense hours. Who keeps the money?"]
        [:p.lead "Allocated loss adjustment expense is what it costs to defend a claim. AI is changing it faster than fee agreements are. Work out what it means for your files."]
        [:form.fields.short {:on {:submit [:form/ignore id]}}
         (for [spec (:calc/inputs calc) :when (shown (:id spec))]
           (input-field calc entry errors (dissoc spec :hint)))]]
       [:div.sheet
        (conclusion-line calc names env errors)
        (bars names env (:calc/bars-title calc) (:calc/bars calc))
        [:p.source "The starting numbers are made up. " (link ctx id "Change all of them")]]]]
     [:div.band
      [:div.inner
       [:h2 "See where it all goes"]
       [:p "Fly from the $29 trillion US economy down to one billed hour, then change the case and see what it adds up to. " (link ctx :zoom "Start the zoom")]
       [:h2 "Calculators"]
       (calculators-for ctx nil)]]
     [:div.band.lines
      [:div.inner
       [:h2 "By line of business"]
       [:div.three
        (for [[id text] [[:workers-comp "Small files, large numbers. Records review is the prize and checking it is the cost."]
                         [:general-liability "Cheaper defense changes which cases are worth fighting."]
                         [:construction-defect "Thousands of documents AI can read, and expert bills it can't touch."]]]
          [:a {:replicant/key (name id) :href (href ctx id)}
           [:strong (:nav (first (filter #(= id (:id %)) reading-pages)))] [:span text]])]]]
     [:div.band
      [:div.inner.two
       [:section
        [:h2 "Coming up"]
        [:p "From January 1, 2027, a California lawyer has to personally verify every citation in a court filing. That's checking time AI can't remove."]
        [:p (link ctx :rules "Read the rules and evidence")]]
       [:section
        [:h2 "Working in Florida?"]
        [:p "Three deadlines there make fast file review worth more than the hours it saves."]
        [:p (link ctx :florida "See Florida's costs and rules")]]
       [:section
        [:h2 "Is it a saving, or did it move?"]
        [:p "The same AI work can show up as defense cost, firm overhead or a carrier's technology budget. Only one of those is ALAE."]
        [:p (link ctx :where-it-lands "See where an AI dollar lands")]]]]]))

(defn- not-found-page [ctx]
  [:main
   [:div.band.blue [:div.inner [:h1 "That page isn't here"] [:p.lead "The link may be old or mistyped."]]]
   [:div.band [:div.inner [:h2 "Try a calculator"] (calculators-for ctx nil)]]])

;; --- Frame ------------------------------------------------------------------

(defn- nav-link [ctx id text current?]
  [:a {:replicant/key (name id) :href (href ctx id) :aria-current (when current? "page")} text])

(defn- states-menu
  "A plain <details>, so it opens on pages that load no script. The key gives
  each page a fresh, closed one."
  [ctx page-id]
  [:details.menu {:replicant/key (str "states-" (name page-id))}
   [:summary {:class (when (state-page? page-id) "current")} "States"]
   [:div.menu-items
    (for [{:keys [id nav]} state-pages]
      (nav-link ctx id nav (= id page-id)))]])

(defn- header [ctx page-id]
  [:header.top
   [:div.inner
    [:a.brand {:href (href ctx :home)} "AIALAE"]
    [:nav {:aria-label "Main"}
     (nav-link ctx :home "Calculators" (or (= :home page-id) (catalog/by-id page-id)))
     (nav-link ctx :rules "Rules" (= :rules page-id))
     (states-menu ctx page-id)
     (for [{:keys [id nav]} reading-pages]
       (nav-link ctx id nav (= id page-id)))]]])

(defn- footer [ctx]
  [:footer
   [:div.inner
    [:p "AIALAE is a public working notebook. It isn't legal, actuarial or accounting advice, and using it doesn't make anyone your lawyer."]
    [:p "What you type stays in your browser. " (link ctx :method "How the calculators work")
     ". " [:a {:href repo-url} "Source code"]
     ". " [:a {:href (str repo-url "/issues")} "Report a mistake"] "."]]])

(defn page
  "The whole page body for `page-id`. Unknown ids get the home page."
  [ctx page-id state]
  (let [doc (some #(when (= page-id (:id %)) (:doc %)) (concat reading-pages state-pages))]
    [:div.page
     [:a.skip {:href "#main"} "Skip to content"]
     (header ctx page-id)
     [:div#main
      (cond
        (= :zoom page-id)       (zoom-page ctx zoom/calc state)
        (catalog/by-id page-id) (calculator-page ctx (catalog/by-id page-id) state)
        (= :rules page-id)      (rules-page ctx)
        (= :florida page-id)    (florida-page ctx doc)
        doc                     (reading-page ctx doc)
        (= :not-found page-id)  (not-found-page ctx)
        :else                   (home-page ctx state))]
     (footer ctx)]))

(def interactive?
  "Pages that need the script. The rest are plain HTML."
  (into #{:home} (keys catalog/by-id)))
