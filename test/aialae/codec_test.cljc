(ns aialae.codec-test
  (:require [aialae.catalog :as catalog]
            [aialae.codec :as codec]
            [aialae.engine :as engine]
            [clojure.test :refer [deftest is]]))

(def calc (catalog/by-id :defense-share))
(def base (engine/default-entry calc))

(deftest untouched-entries-make-clean-links
  (is (= "" (codec/encode calc base)))
  (is (= base (codec/decode calc ""))))

(deftest links-round-trip
  (let [entry (-> base
                  (assoc-in [:inputs 'defense] "$250,000")
                  (assoc-in [:tables 'carriers 0 'carriers/name] "Müller & Söhne 100% #1 + \"x\"")
                  (update-in [:tables 'carriers] pop))]
    (is (= entry (codec/decode calc (codec/encode calc entry))))))

(defn- hostile [data] (codec/decode calc (codec/encode calc (merge {:inputs {} :tables {}} data))))

(deftest a-hostile-link-changes-nothing-it-should-not
  (doseq [junk ["%" "%7B" "%5B1%202%5D" "%23%3Djs%20%7B%7D" "nil" "42"]]
    (is (= base (codec/decode calc junk)) junk))
  (is (= base (hostile {:inputs {'evil "1" 'defense 12}})) "unknown names and non-text are dropped")
  (is (= "400,000" (get-in (hostile {:inputs {'defense (apply str (repeat 500 "9"))}}) [:inputs 'defense])))
  (is (= 60 (count (get-in (hostile {:tables {'carriers (vec (repeat 5000 {'carriers/name "a"}))}})
                           [:tables 'carriers])))))
