(ns aialae.catalog
  "The data files, loaded once. To add a calculator, write its EDN file and add
  one line here."
  (:require [clojure.edn :as edn]
            #?(:clj [clojure.java.io :as io]
               :cljs [shadow.resource :as rc])))

#?(:clj (defn- text [path] (slurp (io/resource path))))

(def calculators
  (mapv edn/read-string
        #?(:clj  (map text ["calculators/fee-deal.edn"
                            "calculators/who-gains.edn"
                            "calculators/savings-split.edn"
                            "calculators/matter-budget.edn"
                            "calculators/task-check.edn"
                            "calculators/settle-or-defend.edn"
                            "calculators/plaintiff-growth.edn"
                            "calculators/defense-share.edn"
                            "calculators/eroding-limits.edn"])
           :cljs [(rc/inline "calculators/fee-deal.edn")
                  (rc/inline "calculators/who-gains.edn")
                  (rc/inline "calculators/savings-split.edn")
                  (rc/inline "calculators/matter-budget.edn")
                  (rc/inline "calculators/task-check.edn")
                  (rc/inline "calculators/settle-or-defend.edn")
                  (rc/inline "calculators/plaintiff-growth.edn")
                  (rc/inline "calculators/defense-share.edn")
                  (rc/inline "calculators/eroding-limits.edn")])))

(def by-id (into {} (map (juxt :calc/id identity)) calculators))

(def rules
  (edn/read-string #?(:clj (text "content/rules.edn") :cljs (rc/inline "content/rules.edn"))))

(def checked
  "States we searched for AI rules without finding one to list."
  (edn/read-string #?(:clj (text "content/states-checked.edn") :cljs (rc/inline "content/states-checked.edn"))))

(def msos
  "Outside money in insurance defense firms, and the day we last looked."
  (edn/read-string #?(:clj (text "content/msos.edn") :cljs (rc/inline "content/msos.edn"))))
