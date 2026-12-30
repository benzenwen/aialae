(ns aialae.site
  "Writes the static site to dist/, and with `preview` a single-file copy to
  preview/index.html. Run it after `shadow-cljs release app`. The functions
  that end in `!` are the only ones that touch the disk."
  (:require [aialae.catalog :as catalog]
            [aialae.mso :as mso]
            [aialae.schema :as schema]
            [aialae.state :as state]
            [aialae.views :as views]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.walk :as walk]
            [malli.core :as m]
            [malli.error :as me]
            [replicant.string :as rs]))

(def origin "https://aialae.com")

(defn data-problems
  "Everything wrong with the site's data, or nil."
  []
  (seq (concat (for [c catalog/calculators, p (schema/problems c)] (assoc p :calculator (:calc/id c)))
               (for [r catalog/rules :when (not (m/validate schema/Rule r))] {:problem :rule :id (:rule/id r)})
               (when-let [e (m/explain schema/Msos catalog/msos)] [{:problem :msos :detail (me/humanize e)}])
               (mso/problems (:entries catalog/msos)))))

(defn- escape [s] (str/escape s {\& "&amp;" \< "&lt;" \> "&gt;" \" "&quot;"}))

(defn render
  "Hiccup -> HTML. Replicant escapes text but not attribute values, so this
  does the attributes. (In the browser they are DOM properties and safe.)"
  [hiccup]
  (rs/render (walk/postwalk #(if (map? %) (update-vals % (fn [v] (if (string? v) (escape v) v))) %)
                            hiccup)))

(defn- html [{:keys [head body scripts]}]
  (str "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n"
       "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
       head "\n</head>\n<body>\n" body "\n" scripts "\n</body>\n</html>\n"))

(defn page-html [{:keys [id path title description unlisted?]}]
  (html
   {:head (str "<title>" (escape (str title " | AIALAE")) "</title>\n"
               "<meta name=\"description\" content=\"" (escape description) "\">\n"
               (when (or unlisted? (= :not-found id)) "<meta name=\"robots\" content=\"noindex\">\n")
               "<link rel=\"canonical\" href=\"" origin path "\">\n"
               "<meta property=\"og:title\" content=\"" (escape title) "\">\n"
               "<meta property=\"og:description\" content=\"" (escape description) "\">\n"
               "<link rel=\"icon\" href=\"/favicon.svg\" type=\"image/svg+xml\">\n"
               "<link rel=\"stylesheet\" href=\"/css/site.css\">")
    :body (str "<div id=\"app\" data-mode=\"site\" data-page=\"" (name id) "\">"
               (render (views/page {:mode :site} id state/initial)) "</div>")
    :scripts (when (views/interactive? id) "<script src=\"/js/app.js\" defer></script>")}))

(defn moved-html
  "Sends an old address to the new one. The script keeps the part after #,
  because shared calculator links hold their numbers there."
  [{:keys [path title]}]
  (html {:head (str "<title>" (escape title) " | AIALAE</title>\n<meta name=\"robots\" content=\"noindex\">\n"
                    "<script>location.replace(\"" path "\"+location.hash)</script>\n"
                    "<noscript><meta http-equiv=\"refresh\" content=\"0;url=" path "\"></noscript>")
         :body (str "<p>This page moved to <a href=\"" path "\">" path "</a>.</p>")}))

(defn sitemap []
  (str "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
       (str/join (map #(str "<url><loc>" origin (:path %) "</loc></url>\n") (remove :unlisted? views/pages)))
       "</urlset>\n"))

(defn preview-html
  "Every page in one file, with styles, fonts and script inside it."
  [{:keys [css js font-uri]}]
  (html
   {:head (str "<title>AIALAE site preview</title>\n"
               "<meta name=\"claude:search\" content=\"A working preview of a website about alternative fee arrangements (AFAs) for defense cases: a short front page with a slider that compares hourly, flat and shared fees, and an unlisted notebook of calculators, state pages and rules behind it.\">\n"
               "<style>" (str/replace css #"url\(\"?/fonts/([^)\"]+)\"?\)" (fn [[_ f]] (str "url(" (font-uri f) ")"))) "</style>")
    :body (str "<div id=\"app\" data-mode=\"preview\" data-page=\"home\">"
               (render (views/page {:mode :preview} :home state/initial)) "</div>")
    :scripts (str "<script>" (str/replace js "</script" "<\\/script") "</script>")}))

;; --- Disk -------------------------------------------------------------------

(defn- write! [path text]
  (io/make-parents path)
  (spit path text))

(defn- copy-tree! [from to]
  (let [root (.toPath (io/file from))]
    (doseq [f (file-seq (io/file from)) :when (.isFile ^java.io.File f)]
      (let [target (io/file to (str (.relativize root (.toPath ^java.io.File f))))]
        (io/make-parents target)
        (io/copy f target)))))

(defn- font-uri! [file]
  (str "data:font/woff2;base64,"
       (.encodeToString (java.util.Base64/getEncoder)
                        (java.nio.file.Files/readAllBytes (.toPath (io/file "public/fonts" file))))))

(defn build! []
  (copy-tree! "public" "dist")
  (doseq [p views/pages]
    (write! (str "dist" (:path p) "index.html") (page-html p))
    (when-let [old (:old-path p)] (write! (str "dist" old "index.html") (moved-html p))))
  (write! "dist/404.html" (page-html {:id :not-found :path "/" :title "Page not found" :description "That page isn't here."}))
  (write! "dist/sitemap.xml" (sitemap))
  (write! "dist/robots.txt" (str "User-agent: *\nAllow: /\nSitemap: " origin "/sitemap.xml\n")))

(defn build-preview! []
  (write! "preview/index.html"
          (preview-html {:css (slurp "public/css/site.css") :js (slurp "dist/js/app.js") :font-uri font-uri!})))

(defn -main [& [target]]
  (if-let [ps (data-problems)]
    (do (run! prn ps) (System/exit 1))
    (do (build!)
        (when (= "preview" target) (build-preview!))
        (println "Wrote" (count views/pages) "pages")
        (shutdown-agents))))
