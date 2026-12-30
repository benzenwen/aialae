(ns aialae.app
  "The only place that touches the browser: rendering, the clipboard, the
  address bar and events. Decisions live in `aialae.state/handle`."
  (:require [aialae.catalog :as catalog]
            [aialae.state :as state]
            [aialae.views :as views]
            [cljs.reader :as reader]
            [replicant.dom :as r]))

(defonce ^:private !state (atom state/initial))

(defn- root [] (js/document.getElementById "app"))
(defn- mode [] (keyword (.. (root) -dataset -mode)))
(defn- fragment [] (subs js/location.hash 1))

(defn- page-id []
  (if (= :preview (mode))
    (let [id (keyword (fragment))] (if (views/page-by-id id) id :home))
    (keyword (.. (root) -dataset -page))))

(defn- render! []
  (r/render (root) (views/page {:mode (mode)} (page-id) @!state)))

(declare dispatch!)

(defn- copy! [text done]
  (let [failed #(dispatch! [:notice/show nil "Couldn't copy. Your browser blocked it."])]
    (if-let [clipboard js/navigator.clipboard]
      (.then (.writeText clipboard text) #(dispatch! [:notice/show nil done]) failed)
      (failed))))

(defn- run-effect! [[effect arg]]
  (case effect
    :show-step (do (when (= :site (mode)) (.replaceState js/history nil "" (str "#" arg)))
                   (js/window.scrollTo 0 0)
                   (some-> (js/document.querySelector "[aria-current=step]")
                           (.scrollIntoView #js {:inline "center" :block "nearest"})))
    :copy-text (copy! arg "Result copied.")
    :copy-link (copy! (str js/location.origin js/location.pathname (when (seq arg) (str "#" arg)))
                      "Link copied. It contains the numbers you entered.")))

(defn- dispatch! [event]
  (let [{:keys [state effects]} (state/handle @!state event)]
    (reset! !state state)
    (run! run-effect! effects)))

(defn- on-dom-event [{:replicant/keys [dom-event]} event]
  (when (= "submit" (.-type dom-event)) (.preventDefault dom-event))
  (dispatch! (mapv #(if (= :event/value %) (.. dom-event -target -value) %) event)))

(defn- turn-page!
  "Left and right arrows turn the walkthrough, unless a slider has them."
  [^js e]
  (when (and (= :deals (page-id)) (not (.-metaKey e)) (not (.-ctrlKey e)) (not (.-altKey e))
             (not (.matches (.-target e) "input,textarea,select")))
    (case (.-key e) "ArrowRight" (dispatch! [:walk/move 1]) "ArrowLeft" (dispatch! [:walk/move -1]) nil)))

(defn- open-link! []
  (when (and (= :site (mode)) (= :deals (page-id)) (seq (fragment)))
    (dispatch! [:walk/go (keyword (fragment))]))
  (when (and (= :site (mode)) (catalog/by-id (page-id)) (seq (fragment)))
    (dispatch! [:link/open (page-id) (fragment)])))

(defn- keep-through-reload!
  "The hosted preview reloads when a new version is published. This hands what
  was typed to the next version."
  []
  (when-let [^js hot (some-> js/window .-claude .-hot)]
    (.snapshot hot #(js-obj "entries" (pr-str (:entries @!state))))
    (.ready hot (fn [data]
                  (when-let [saved (some-> data (aget "entries"))]
                    (swap! !state update :entries merge
                           (select-keys (reader/read-string saved) (keys catalog/by-id))))))))

(defn init! []
  (r/set-dispatch! on-dom-event)
  ;; The build already put this page's HTML here. Replace it with a live copy.
  (set! (.-textContent (root)) "")
  (add-watch !state ::render (fn [_ _ before after] (when (not= before after) (render!))))
  (.addEventListener js/window "hashchange"
                     (fn [_]
                       (if (= :preview (mode))
                         (do (render!) (js/window.scrollTo 0 0)
                   (some-> (js/document.querySelector "[aria-current=step]")
                           (.scrollIntoView #js {:inline "center" :block "nearest"})))
                         (open-link!))))
  (.addEventListener js/document "keydown" turn-page!)
  (render!)
  (open-link!)
  (when (= :preview (mode)) (keep-through-reload!)))
