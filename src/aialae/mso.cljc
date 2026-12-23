(ns aialae.mso
  "Where each defense MSO or firm stands, worked out from its dated events.
  The shapes are in `aialae.schema`.")

(def stages
  "Furthest along first."
  [:closed :announced :letter :talks :looking :funded])

(def ^:private confirmed? #{:filing :announcement :on-record})

(defn latest [{:mso/keys [events]}] (peek events))
(defn stage [entry] (:event/stage (latest entry)))

(defn reported?
  "True when the latest news comes from someone other than the parties."
  [entry]
  (not (confirmed? (:event/from (latest entry)))))

(defn ranked
  "Furthest along first, and by name within a stage."
  [entries]
  (sort-by (juxt (comp (zipmap stages (range)) stage) :mso/name) entries))

(defn problems
  "What a shape can't express: ids are unique, events run in date order, and
  no deal is called announced or closed on the word of an outsider."
  [entries]
  (seq (concat
        (for [[id n] (frequencies (map :mso/id entries)) :when (> n 1)]
          {:problem :duplicate :id id})
        (for [{:mso/keys [id events]} entries
              :when (not= events (sort-by :event/date events))]
          {:problem :events-out-of-order :id id})
        (for [{:mso/keys [id events]} entries
              {:event/keys [stage from date]} events
              :when (and (#{:closed :announced} stage) (not (confirmed? from)))]
          {:problem :unconfirmed-deal :id id :date date}))))
