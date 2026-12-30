(ns aialae.site-test
  (:require [malli.core :as m]
            [aialae.schema :as schema]
            [aialae.catalog :as catalog]
            [aialae.jurisdiction :as jurisdiction]
            [aialae.site :as site]
            [aialae.state :as state]
            [aialae.views :as views]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(def html (into {} (map (juxt :path site/page-html)) views/pages))
(defn- all [re s] (map second (re-seq re s)))

(deftest pages-are-whole
  (doseq [[path page] html]
    (testing path
      (is (= 1 (count (re-seq #"<h1" page))))
      (is (not (re-find #"NaN|(?<!\w)n/a(?!\w)|>nil<|Infinity|:page/link" page)))
      (is (= (count (all #" id=\"([^\"]+)\"" page)) (count (set (all #" id=\"([^\"]+)\"" page)))) "ids are unique"))))

(deftest links-inside-the-site-go-somewhere
  (doseq [[path page] html]
    (is (empty? (set/difference (set (all #"<a [^>]*href=\"(/[^\"]*)\"" page)) (set (keys html)))) path)))

(deftest every-input-has-a-name
  (doseq [[path page] html
          input (re-seq #"<input[^>]*>" page)
          :let [id (second (re-find #" id=\"([^\"]+)\"" input))]]
    (is (or (str/includes? input "aria-label=") (str/includes? page (str "for=\"" id "\""))) (str path " " id))))

(deftest only-interactive-pages-load-the-script
  (is (= views/interactive? (set (for [{:keys [id path]} views/pages :when (str/includes? (html path) "app.js")] id)))))

(deftest what-people-type-is-escaped
  (let [s (:state (state/handle state/initial [:cell/set :defense-share 'carriers 0 'carriers/name "<img src=x onerror=1>"]))]
    (is (not (str/includes? (site/render (views/page {:mode :site} :defense-share s)) "<img")))))

(deftest a-bad-number-explains-itself
  (let [s (:state (state/handle state/initial [:input/set :savings-split 'hours "abc"]))
        page (site/render (views/page {:mode :site} :savings-split s))]
    (is (str/includes? page "Enter a number"))
    (is (str/includes? page "Fix the marked fields"))))

(deftest florida-shows-its-numbers-and-every-florida-rule
  (let [page (html "/inside/states/florida/")]
    (is (str/includes? page "$309,626,446"))
    (is (str/includes? page "$271,873,825"))
    (is (str/includes? page "13.5%"))
    (testing "the NAIC's warning travels with the estimate made from its numbers"
      (is (str/includes? page "About 21%"))
      (is (str/includes? page "warns against drawing conclusions from one year")))
    (doseq [{:law/keys [id state]} jurisdiction/laws]
      (is (= (= "FL" state) (str/includes? page (str "id=\"law-" (name id) "\""))) id))))

(deftest rules-are-grouped-by-state-and-reachable
  (let [page (html "/inside/rules/")]
    (doseq [{:rule/keys [id]} catalog/rules]
      (is (= 1 (count (re-seq (re-pattern (str "id=\"rule-" (name id) "\"")) page))) id))
    (is (= (set (all #"href=\"#(state-[a-z]+)\"" page))
           (set (all #"<section[^>]* id=\"(state-[a-z]+)\"" page))
           (set (map #(str "state-" (str/lower-case (:rule/state %))) catalog/rules))))))

(deftest a-dead-bill-or-a-proposal-is-never-called-a-law
  (let [page  (html "/inside/rules/")
        label (fn [id] (second (re-find (re-pattern (str "id=\"rule-" (name id) "\".*?<strong>([^<]+)</strong>")) page)))]
    (is (= "Dead bill" (label :fl-hb-527)))
    (is (= "Law" (label :fl-rule-2-515)))
    (doseq [{:rule/keys [id status]} catalog/rules :when status]
      (is (#{"Dead bill" "Under discussion"} (label id)) id))))

(deftest every-page-reaches-every-state-from-the-menu
  (doseq [[path page] html :when (not (#{"/" "/deals/"} path))
          :let [menu (second (re-find #"(?s)<details[^>]* class=\"menu\"[^>]*>(.*?)</details>" page))]]
    (is (= (cons "/inside/states/" (map #(str "/inside/states/" (name (:id %)) "/") views/state-pages))
           (all #"href=\"([^\"]+)\"" menu))
        path)
    (is (= (str/starts-with? path "/inside/states/") (str/includes? menu "aria-current")) path)))

(deftest every-state-rule-and-figure-is-on-its-page
  (doseq [{:keys [id state]} views/state-pages
          :let [page (html (str "/inside/states/" (name id) "/"))]]
    (testing state
      (doseq [law jurisdiction/laws :when (= state (:law/state law))]
        (is (str/includes? page (str "id=\"law-" (name (:law/id law)) "\"")) (:law/id law)))
      (doseq [rule catalog/rules :when (= state (:rule/state rule))]
        (is (str/includes? page (str "id=\"rule-" (name (:rule/id rule)) "\"")) (:rule/id rule))))))

(deftest naic-numbers-show-only-where-agreed-and-never-without-the-warning
  ;; Florida first, then ten more on 2026-12-23. The other rows in the file stay off the site.
  (let [agreed #{"FL" "GA" "LA" "MA" "NC" "NJ" "OH" "SC" "TN" "VA" "WA"}
        slug   (into {} (map (juxt :state #(str "/inside/states/" (name (:id %)) "/"))) views/state-pages)
        times  (fn [s page] (dec (count (str/split page (re-pattern (java.util.regex.Pattern/quote s)) -1))))
        {:keys [source disclaimer]} jurisdiction/naic]
    (is (= (set (map slug agreed))
           (set (for [[path page] html :when (str/includes? page (:url source))] path))))
    (doseq [[path page] html]
      (is (= (times (:url source) page) (times (str/replace disclaimer "'" "&apos;") page)) path))))

(deftest searched-states-are-valid-and-listed
  (is (m/validate schema/Checked catalog/checked))
  (doseq [[state found] (:states catalog/checked)
          :when (not-any? #(= state (:rule/state %)) catalog/rules)]
    (is (str/includes? (html "/inside/states/") (jurisdiction/state-names state)) found)))

(deftest only-the-front-page-is-listed
  (is (= ["https://aialae.com/"] (all #"<loc>([^<]+)</loc>" (site/sitemap))))
  (doseq [[path page] html]
    (is (= (not= "/" path) (str/includes? page "content=\"noindex\"")) path))
  (is (not (str/includes? (html "/") "/inside")) "the front page doesn't point to the notebook")
  (is (not (str/includes? (site/page-html {:id :not-found :path "/" :title "x" :description "x"}) "/inside"))))

(deftest every-address-from-v0-1-still-works
  (let [old (into {} (keep #(when (:old-path %) [(:old-path %) %])) views/pages)]
    (is (= 60 (count (set (keys old)))))
    (doseq [[path page] old]
      (is (= (:path page) (str "/inside" path)))
      (is (contains? html (:path page)))
      (is (str/includes? (site/moved-html page) (str "location.replace(\"" (:path page) "\"+location.hash)"))))))

(deftest the-front-page-tells-the-story-for-each-case
  (let [page (fn [pace] (site/render (views/page {:mode :site} :home (:state (state/handle state/initial [:input/set :fee-deal 'pace pace])))))]
    (is (str/includes? (page "80") "the client saves all <strong>$4,000</strong> and the firm makes <strong>$2,000</strong> less"))
    (is (str/includes? (page "80") "the client saves <strong>$1,000</strong> and the firm makes <strong>$1,000</strong> more"))
    (is (str/includes? (page "100") "Everything went to plan"))
    (is (str/includes? (page "200") "the client pays the extra <strong>$20,000</strong>"))))
