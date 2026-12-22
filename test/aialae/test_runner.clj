(ns aialae.test-runner
  "Finds and runs every *_test file under test/."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :as t]))

(defn- test-namespaces []
  (->> (file-seq (io/file "test"))
       (keep #(second (re-find #"test/(.+_test)\.cljc?$" (str %))))
       (map #(symbol (-> % (str/replace "/" ".") (str/replace "_" "-"))))
       sort))

(defn -main []
  (let [nses (test-namespaces)]
    (run! require nses)
    (let [{:keys [fail error]} (apply t/run-tests nses)]
      (shutdown-agents)
      (System/exit (if (zero? (+ fail error)) 0 1)))))
