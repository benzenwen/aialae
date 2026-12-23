(ns aialae.format
  "Numbers to text and back."
  (:require [clojure.string :as str]))

(def missing "n/a")

(defn- fixed
  "`x` (not negative) with `places` decimals and thousands separators."
  [x places]
  (let [scale  (reduce * (repeat places 10))
        scaled #?(:clj (Math/round (double (* x scale))) :cljs (js/Math.round (* x scale)))
        whole  (quot scaled scale)
        part   (rem scaled scale)
        commas (str/replace (str whole) #"\B(?=(\d{3})+(?!\d))" ",")]
    (if (zero? places)
      commas
      (let [digits (str part)]
        (str commas "." (str/join (repeat (- places (count digits)) "0")) digits)))))

(defn- decimal [x places]
  (let [s (fixed x places)]
    (if (str/includes? s ".") (str/replace s #"\.?0+$" "") s)))

(defn number
  "`x` in `unit`, ready to read: $1,250, 12.5 hours, 40%."
  [unit x]
  (if (nil? x)
    missing
    (let [size (abs x)
          body (case unit
                 :usd           (str "$" (fixed size 0))
                 :usd-per-hour  (str "$" (let [s (fixed size 2)] (str/replace s #"\.00$" "")) "/hour")
                 :usd-per-month (str "$" (fixed size 0) "/month")
                 :hours         (let [s (decimal size 1)] (str s (if (= "1" s) " hour" " hours")))
                 :months        (let [s (decimal size 1)] (str s (if (= "1" s) " month" " months")))
                 :percent       (str (decimal (* 100 size) 1) "%")
                 (if (< size 100) (decimal size 2) (fixed size 0)))
          zero-ish? (not (re-find #"[1-9]" body))]
      (if (and (neg? x) (not zero-ish?)) (str "−" body) body))))

(defn parse
  "What someone typed -> a number, or nil. Accepts $, %, commas and spaces, and
  reads a percentage as a fraction."
  [unit raw]
  (let [text (str/replace (str raw) #"[$,%\s]" "")]
    (when (re-matches #"-?(\d+\.?\d*|\.\d+)" text)
      (let [n #?(:clj (Double/parseDouble text) :cljs (js/parseFloat text))]
        (if (= :percent unit) (/ n 100) n)))))

(defn field
  "A stored number as it should sit in an input box: no unit, since the box
  shows that beside it."
  [unit x]
  (decimal (if (= :percent unit) (* 100 x) x) 2))

(def ^:private sizes [[1e12 "trillion" "T"] [1e9 "billion" "B"] [1e6 "million" "M"]])

(defn- scaled-usd [x suffix]
  (if-let [[size word letter] (some (fn [[size :as s]] (when (>= x (* 0.9995 size)) s)) sizes)]
    (str "$" (decimal (/ x size) (if (< (/ x size) 10) 2 1)) (suffix word letter))
    (number :usd x)))

(defn words-usd
  "A dollar amount to read: $116.8 billion, $60 million, $8,033."
  [x]
  (scaled-usd x (fn [word _] (str " " word))))

(defn short-usd
  "The same, for a crowded label: $116.8B."
  [x]
  (scaled-usd x (fn [_ letter] letter)))
