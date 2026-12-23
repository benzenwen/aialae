(ns aialae.mso-test
  (:require [aialae.catalog :as catalog]
            [aialae.format :as fmt]
            [aialae.mso :as mso]
            [aialae.schema :as schema]
            [aialae.site :as site]
            [aialae.views :as views]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [malli.core :as m]))

(defn- event [date stage from] {:event/date date :event/stage stage :event/from from})
(defn- entry [id & events] {:mso/id id :mso/name (name id) :mso/events (vec events)})

(deftest the-latest-event-sets-the-stage
  (let [e (entry :a (event "2026-08" :talks :on-record) (event "2026-12-14" :letter :unnamed-sources))]
    (is (= :letter (mso/stage e)))
    (is (mso/reported? e))
    (is (not (mso/reported? (update e :mso/events pop))))))

(deftest furthest-along-comes-first
  (is (= [:d :b :c :a]
         (map :mso/id (mso/ranked [(entry :a (event "2026-01" :looking :adviser))
                                   (entry :c (event "2026-01" :talks :on-record))
                                   (entry :b (event "2026-01" :talks :on-record))
                                   (entry :d (event "2026-01" :closed :announcement))])))))

(deftest the-checker-catches-mistakes
  (let [found #(set (map :problem (mso/problems %)))]
    (is (nil? (mso/problems (:entries catalog/msos))))
    (is (= #{:duplicate} (found [(entry :a (event "2026-01" :talks :on-record)) (entry :a (event "2026-01" :talks :on-record))])))
    (is (= #{:events-out-of-order} (found [(entry :a (event "2026-02" :talks :on-record) (event "2026-01" :talks :on-record))])))
    (doseq [stage [:announced :closed], from [:unnamed-sources :adviser]]
      (is (= #{:unconfirmed-deal} (found [(entry :a (event "2026-01" stage from))]))))
    (is (not (m/validate schema/Msos (update-in catalog/msos [:entries 0] dissoc :mso/unknown))))))

(deftest dates-read-as-words
  (is (= "October 19, 2026" (fmt/day "2026-10-19")))
  (is (= "August 2026" (fmt/day "2026-08")))
  (is (= "December 4, 2026" (fmt/day "2026-12-04"))))

(deftest the-page-shows-everything-with-its-source
  (let [page (site/page-html (views/page-by-id :defense-msos))
        rows (into {} (map (juxt #(second (re-find #"<strong>([^<]+)" %)) identity))
                   (re-seq #"(?s)<tr>.*?</tr>" (second (str/split page #"<tbody>"))))]
    (doseq [{:mso/keys [id events] :as e} (:entries catalog/msos)
            :let [row (rows (str/replace (:mso/name e) "&" "&amp;"))]]
      (testing id
        (is (str/includes? page (str "id=\"mso-" (name id) "\"")))
        (is (= (mso/reported? e) (str/includes? (second (re-seq #"(?s)<td>.*?</td>" row)) ", reported")))
        (doseq [{:event/keys [source]} events]
          (is (str/includes? page (str "href=\"" (:url source) "\""))))))))
