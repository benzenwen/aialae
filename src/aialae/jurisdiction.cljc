(ns aialae.jurisdiction
  "ALAE by state. Pure functions over the data in resources/jurisdictions."
  (:require [clojure.edn :as edn]
            #?(:clj [clojure.java.io :as io]
               :cljs [shadow.resource :as rc])))

#?(:clj (defn- text [path] (slurp (io/resource path))))

(def state-names
  {"US" "Nationwide and federal" "FL" "Florida" "CA" "California" "TX" "Texas" "NY" "New York"
   "IL" "Illinois" "PA" "Pennsylvania" "NV" "Nevada" "AZ" "Arizona" "CO" "Colorado"
   "GA" "Georgia" "SC" "South Carolina" "TN" "Tennessee" "VA" "Virginia"})

(def naic
  (edn/read-string #?(:clj (text "jurisdictions/naic-2024.edn") :cljs (rc/inline "jurisdictions/naic-2024.edn"))))

(def figures
  (edn/read-string #?(:clj (text "jurisdictions/figures.edn") :cljs (rc/inline "jurisdictions/figures.edn"))))

(def laws
  (edn/read-string #?(:clj (text "jurisdictions/laws.edn") :cljs (rc/inline "jurisdictions/laws.edn"))))

(defn adjusting-rate
  "Adjusting cost per dollar of loss, nationally, for one line."
  [{:keys [adjusting]} line]
  (let [{:keys [adjusting-k losses-k]} (adjusting line)]
    (/ (double adjusting-k) losses-k)))

(defn defense-cost
  "Takes the national adjusting cost back out of one state's LAE. Returns
  defense cost as a share of premium and of losses, and in thousands of dollars."
  [naic {:keys [state line premium-k losses lae]}]
  (let [dcc (- lae (* (adjusting-rate naic line) losses))]
    {:state state
     :line line
     :of-premium dcc
     :of-losses (when (pos? losses) (/ dcc losses))
     :amount-k (* dcc premium-k)}))

(defn defense-cost-in [naic state line]
  (some->> (:rows naic)
           (filter #(= [state line] ((juxt :state :line) %)))
           first
           (defense-cost naic)))
