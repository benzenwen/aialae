(ns aialae.codec
  "Puts an entry in a link and gets it back. Only what differs from the
  calculator's defaults goes in the link. What comes back is untrusted, so
  `decode` keeps only known names and short strings."
  (:require [aialae.engine :as engine]
            [clojure.edn :as edn]
            [clojure.string :as str]))

(def ^:private max-rows 60)
(def ^:private max-text 80)

(defn- encode-uri [s]
  #?(:clj  (str/replace (java.net.URLEncoder/encode ^String s "UTF-8") "+" "%20")
     :cljs (js/encodeURIComponent s)))

(defn- decode-uri [s]
  #?(:clj  (java.net.URLDecoder/decode ^String (str/replace s "+" "%2B") "UTF-8")
     :cljs (js/decodeURIComponent s)))

(defn- changes [calc entry]
  (let [base (engine/default-entry calc)]
    (into {}
          (keep (fn [part]
                  (when-let [changed (seq (remove (fn [[k v]] (= v (get-in base [part k])))
                                                  (part entry)))]
                    [part (into {} changed)])))
          [:inputs :tables])))

(defn encode
  "The part of a link after `#`, or an empty string when nothing was changed."
  [calc entry]
  (let [changed (changes calc entry)]
    (if (seq changed) (encode-uri (pr-str changed)) "")))

(defn- text? [x] (and (string? x) (<= (count x) max-text)))

(defn- clean-row [columns row]
  (when (map? row)
    (into {} (for [{:keys [id unit]} columns
                   :let [v (get row id)]]
               [id (if (text? v) v (if unit "0" ""))]))))

(defn decode
  "The entry a link describes. Anything unreadable falls back to the defaults."
  [{:calc/keys [inputs tables] :as calc} fragment]
  (let [base (engine/default-entry calc)
        data (try (let [x (edn/read-string (decode-uri fragment))] (when (map? x) x))
                  (catch #?(:clj Exception :cljs :default) _ nil))
        typed (when (map? (:inputs data)) (:inputs data))
        rows  (when (map? (:tables data)) (:tables data))]
    {:inputs (into (:inputs base)
                   (for [{:keys [id]} inputs
                         :let [v (get typed id)]
                         :when (text? v)]
                     [id v]))
     :tables (into (:tables base)
                   (for [{:keys [id columns]} tables
                         :let [v (get rows id)]
                         :when (vector? v)]
                     [id (into [] (comp (take max-rows) (keep #(clean-row columns %))) v)]))}))
