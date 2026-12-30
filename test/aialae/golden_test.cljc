(ns aialae.golden-test
  "Every calculator against answers worked out by hand, plus rules that must
  hold for any numbers at all."
  (:require [aialae.catalog :as catalog]
            [aialae.engine :as engine]
            [clojure.test :refer [deftest is testing]]
            [clojure.test.check.clojure-test :refer [defspec]]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]))

(defn- near? [a b] (and (some? a) (< (abs (- a b)) 0.01)))

(defn- answers [calc-id typed]
  (let [calc (catalog/by-id calc-id)]
    (:env (engine/run calc (update (engine/default-entry calc) :inputs merge typed)))))

(defn- check [env expected]
  (doseq [[id want] expected]
    (is (near? (env id) want) (str id " was " (env id) ", expected " want))))

(deftest fee-deal
  ;; Planned: 100 h x $200 = $20,000, costing the firm $100 an hour, so it keeps $10,000.
  ;; Done in 80 h: hourly $16,000 less $8,000 of cost. Shared: the client gets 25% of the $4,000.
  (check (answers :fee-deal {})
         '{worked 80 saved 20 over 0 gap 4000 hourly 16000 flat 20000 shared 19000 plan-keeps 10000
           hourly-keeps 8000 flat-keeps 12000 shared-keeps 11000 hourly-change -2000 shared-change 1000 top-share 0.5})
  ;; An even split gives the firm nothing for being faster.
  (check (answers :fee-deal '{client-share "50"}) '{shared 18000 shared-change 0})
  ;; Twice as long: hourly $40,000. Shared, the client pays half of the extra $20,000. Cost is $20,000.
  (check (answers :fee-deal '{pace "200"})
         '{over 100 gap 20000 hourly 40000 flat 20000 shared 30000 hourly-keeps 20000 flat-keeps 0 shared-keeps 10000})
  (check (answers :fee-deal '{pace "100"}) '{gap 0 hourly 20000 flat 20000 shared 20000 hourly-change 0 shared-change 0}))

(defspec the-firm-gains-from-speed-only-below-the-top-share 200
  (prop/for-all [cost (gen/choose 1 199) share (gen/choose 0 100)]
    (let [{:syms [shared-change top-share]} (answers :fee-deal {'cost (str cost) 'client-share (str share)})
          room (- top-share (/ share 100.0))]
      (or (< (abs room) 1e-6) (= (pos? room) (pos? shared-change))))))

(deftest who-gains
  ;; 100 h x $200 = $20,000 beside a $60,000 payment, so defense is 25%. 15 h saved = $3,000.
  ;; Defense firm: half of 15 x $130 = $975 of labor moved, less $3,000 of fees and the $500 tool.
  ;; Plaintiff's firm: $24,000 fee x 5.8% = $1,392.
  (check (answers :who-gains {})
         '{share 0.25 net-bill 3000 carrier 3000 defense -2525 plaintiff 1392 claimant 0 break-even 0.05})
  ;; The payment rises $6,000. Fee on it $2,400, and 5.8% of the $26,400 fee is $1,531.20.
  (check (answers :who-gains '{change "10"})
         '{carrier -3000 carrier-loss 3000 defense -2525 plaintiff 3931.2 claimant 3600})
  ;; A flat fee keeps the $3,000 with the firm, and the carrier pays for the tool.
  (check (answers :who-gains '{kept "100" tool-billed "100"}) '{carrier -500 defense 975}))

(deftest plaintiff-growth
  ;; $11,954,000 of fees x 5.8% = $693,332. At $4,267 each, 162.486993 clients, 65% paid = 105.616546.
  ;; A quarter are new claims: 26.404136 x $32,308 = $853,064.84, plus 31% x $20,000 each = $163,705.65.
  (check (answers :plaintiff-growth {})
         '{freed-money 693332 extra-signed 162.486993 extra-resolved 105.616546 growth 0.105617
           new-claims 26.404136 payments 853064.84 defense-total 163705.65 total 1016770.48}))

(deftest savings-split
  ;; 100 h × 50% × 40% = 20 h saved, less 5 h checking = 15. 85 h × $200 = $17,000.
  ;; Firm cost: 85 × $130 + half of 15 × $130 (idle time) + $150 tool = $12,175.
  (check (answers :savings-split {})
         '{net-saved 15 bill-hourly 17000 payer-hourly 3000 firm-cost 12175 margin-before 7000
           firm-hourly -2175 payer-flat 1000 firm-flat -175 payer-split 1500 firm-split -675
           even-rate 225.588235}))

(deftest savings-split-when-checking-takes-too-long
  ;; 20 h saved, 30 h of checking: 110 h. Bill $22,000, firm cost 110 × 130 + 150 = $14,450.
  (check (answers :savings-split '{review "30"})
         '{net-saved -10 bill-hourly 22000 payer-hourly -2000 firm-cost 14450 firm-hourly 550}))

(deftest task-check
  (check (answers :task-check {})
         '{hours-saved 4.5 time-value 900 error-change 100 net 775 net-year 31000
           review-limit 6.375 slip-limit 0.205}))

(deftest settle-or-defend
  (check (answers :settle-or-defend {})
         '{expected 90000 defense-after 49000 saved 11000 total-before 150000 total-after 139000
           drift 0.122222}))

(deftest settle-or-defend-when-the-payment-moves
  ;; The expected $90,000 falls 10% to $81,000, plus $49,000 of defense.
  (check (answers :settle-or-defend '{shift "-10"}) '{expected-after 81000 total-after 130000 total-before 150000}))

(deftest eroding-limits
  (check (answers :eroding-limits {})
         '{left-now 850000 left-before 400000 left-after 512500 gone-before 34 gone-after 45.333333
           short-before 100000 short-after 0 protected 112500}))

(deftest matter-budget
  ;; Before: 14×210 + 10×210 + 30×195 + 40×130 + 45×210 + 20×210 + 30×210 + 16×210 = 39,400.
  ;; After, hours: 12.2, 8, 21, 25, 38, 19, 25, 14.4 at the same rates.
  ;;   210 × (12.2+8+38+19+25+14.4) = 210 × 116.6 = 24,486; 21×195 = 4,095; 25×130 = 3,250.
  (check (answers :matter-budget {})
         '{fees-before 39400 fees-after 31831 other 36000 budget-before 75400 budget-after 67831
           saved 7569 saved-share 0.100385 reach 0.522546}))

(deftest defense-share
  (let [env (answers :defense-share {})]
    (doseq [[id want] '{carriers/equal     [133333.33 133333.33 133333.33]
                        carriers/by-time   [200000 66666.67 133333.33]
                        carriers/by-limits [171428.57 114285.71 114285.71]}]
      (is (every? true? (map near? (env id) want)) (str id " was " (env id))))
    (check env '{method-swing 66666.67 saved 60000 defense-after 340000})))

;; --- Rules that hold for any numbers ----------------------------------------

(def ^:private money (gen/choose 0 2000000))
(def ^:private percent (gen/choose 0 100))

(defspec one-total-however-the-fee-splits-it 200
  (prop/for-all [hours (gen/choose 1 2000) rate (gen/choose 50 900) cost (gen/choose 20 600)
                 touched percent cut percent review (gen/choose 0 200) tool (gen/choose 0 9000)
                 billed percent refill percent discount percent kept percent]
    (let [env (answers :savings-split
                       (update-vals {'hours hours 'rate rate 'cost cost 'touched touched 'cut cut
                                     'review review 'tool tool 'tool-billed billed 'refill refill
                                     'discount discount 'kept kept} str))
          both (fn [a b] (+ (env a) (env b)))]
      (and (near? (both 'payer-hourly 'firm-hourly) (both 'payer-flat 'firm-flat))
           (near? (both 'payer-hourly 'firm-hourly) (both 'payer-split 'firm-split))))))

(defspec carriers-pay-the-whole-bill 200
  (prop/for-all [defense money
                 rows (gen/vector (gen/tuple (gen/choose 1 240) (gen/choose 1 5000000)) 1 12)]
    (let [calc  (catalog/by-id :defense-share)
          entry {:inputs {'defense (str defense) 'cut "15"}
                 :tables {'carriers (mapv (fn [[m l]] {'carriers/name "x" 'carriers/months (str m) 'carriers/limit (str l)}) rows)}}
          env   (:env (engine/run calc entry))]
      (every? #(near? (reduce + (env %)) defense)
              '[carriers/equal carriers/by-time carriers/by-limits]))))

(defspec limits-never-go-below-zero-and-ai-never-shrinks-them 200
  (prop/for-all [limit money spent money burn (gen/choose 0 200000) months (gen/choose 0 120) cut percent]
    (let [env (answers :eroding-limits (update-vals {'limit limit 'spent spent 'burn burn 'months months 'cut cut} str))]
      (and (>= (env 'left-before) 0) (>= (+ (env 'left-after) 0.001) (env 'left-before))))))

(defspec break-even-points-break-even 200
  (prop/for-all [by-hand (gen/choose 1 60) review (gen/choose 0 20) value (gen/choose 20 900) tool (gen/choose 0 500)]
    (let [typed (update-vals {'by-hand by-hand 'review review 'hour-value value 'tool tool} str)
          limit ((answers :task-check typed) 'review-limit)
          calc  (catalog/by-id :task-check)
          env   (:env (engine/run calc (update (engine/default-entry calc) :inputs merge typed {'review (str limit)})))]
      ;; A limit held at zero means no amount of checking pays.
      (or (zero? limit) (re-find #"[eE]" (str limit)) (near? (env 'net) 0)))))

(defspec money-only-moves-between-the-four-sides 200
  ;; Whatever the fee, the outcome or who buys the tool, the four changes add up
  ;; to the labor each side stopped paying for, less the tool.
  (prop/for-all [hours (gen/choose 1 2000) rate (gen/choose 50 900) cost (gen/choose 20 600)
                 cut percent refill percent kept percent tool (gen/choose 0 9000) billed percent
                 payment money change (gen/choose -100 100) fee percent freed percent]
    (let [env (answers :who-gains
                       (update-vals {'hours hours 'rate rate 'cost cost 'cut cut 'refill refill 'kept kept
                                     'tool tool 'tool-billed billed 'payment payment 'change change
                                     'fee fee 'freed freed} str))]
      (near? (+ (env 'carrier) (env 'defense) (env 'plaintiff) (env 'claimant))
             (- (+ (env 'labor-moved) (env 'freed-money)) tool)))))
