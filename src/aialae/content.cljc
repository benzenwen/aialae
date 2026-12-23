(ns aialae.content
  "The words on the reading pages, as hiccup. Links to pages on this site use
  `[:page/link id text]`, which `aialae.views` turns into a real link.")

(def where-it-lands
  {:title "Where an AI dollar lands"
   :intro "ALAE is the cost of handling one claim that can be charged to that claim: defense counsel, experts, court reporters, records. AI blurs that line, because the same work can move from a lawyer's invoice to a firm's software bill or a carrier's technology budget. A claim can look cheaper while the company spends the same."
   :sections
   [[:section
     [:h2 "Six places to look"]
     [:p "This is our reading, and no regulator has signed off on it. Accounting treatment depends on the carrier, so check with yours."]
     [:div.scroll
      [:table.reading
       [:thead [:tr [:th "The spending"] [:th "Where it usually lands"] [:th "What to ask"]]]
       [:tbody
        [:tr [:td "Defense counsel's time using AI, billed by the hour"] [:td "ALAE"] [:td "Does the entry say AI was used, and for what?"]]
        [:tr [:td "An AI charge billed to one matter"] [:td "ALAE, if the payer allows it"] [:td "Is it a real per-use cost, or a share of a subscription?"]]
        [:tr [:td "The law firm's AI subscription"] [:td "The firm's overhead, so eventually its rate"] [:td "Who agreed the rate, and did they know?"]]
        [:tr [:td "A carrier's litigation management or analytics platform"] [:td "Often ALAE (DCC), even when it's in-house"] [:td "Is it charged to files, and by what formula?"]]
        [:tr [:td "AI that helps adjusters triage, reserve or write notes"] [:td "ULAE (adjusting and other)"] [:td "Did work move here from counsel's bill?"]]
        [:tr [:td "Counsel's work on whether there is coverage"] [:td "ULAE (adjusting and other)"] [:td "Is it on its own bill, apart from the defense?"]]]]]]
    [:section
     [:h2 "Why the bucket matters"]
     [:ul
      [:li "Reinsurance and large-deductible programs often share ALAE and leave ULAE with the carrier. Moving cost between them changes who pays."]
      [:li "When defense erodes the policy limit, ALAE savings protect the insured. See " [:page/link :eroding-limits "when defense cost eats the limit"] "."]
      [:li "Panel scorecards compare ALAE per claim. A firm that does more with AI and a carrier that takes work in-house look the same on that chart."]]]
    [:section
     [:h2 "Four numbers to track together"]
     [:ol
      [:li "ALAE per closed claim, by line and by state."]
      [:li "ULAE and technology spending, so moved cost shows up."]
      [:li "Indemnity paid. Cheaper defense that ends in bigger settlements isn't a saving. Try " [:page/link :settle-or-defend "defense savings against the settlement"] "."]
      [:li "Hours tagged as AI-assisted. Without the tag, none of this can be measured."]]]]})

(def workers-comp
  {:title "AI and ALAE in workers' comp"
   :intro "Files are small and there are a lot of them. The defense bill on one claim is modest, so the savings come from doing the same task well a thousand times."
   :line :wc
   :sections
   [[:section
     [:h2 "Where the hours are"]
     [:p "Medical records come first: reading them, putting them in date order, and writing to the medical evaluator. After that come the claimant's deposition, conferences, and settlement papers. Hearings and testimony are the part AI can't shorten."]]
    [:section
     [:h2 "What AI changes"]
     [:ul
      [:li "Records summaries and chronologies get much faster. The checking doesn't, and a missed prior injury can cost more than the whole summary."]
      [:li "Cumulative trauma claims bring more records, more employers and more litigation, so they gain the most."]
      [:li "Benefit notices, letters and settlement forms follow set patterns and are easy to draft and easy to get slightly wrong."]]]
    [:section
     [:h2 "What to watch"]
     [:ul
      [:li "The Appeals Board has already sanctioned a defense lawyer and firm over citations an AI tool invented. See " [:page/link :rules "the rules page"] "."]
      [:li "California's rate analysis counts medical-legal evaluations as medical, not ALAE. Check that your program does the same before comparing numbers."]
      [:li "Records hold sensitive health information. Check where the tool sends it."]]]
    [:section
     [:h2 "Questions we're still working on"]
     [:ul
      [:li "How much checking time does a 1,000-page records summary really need?"]
      [:li "Do faster summaries lead to earlier settlements, or only cheaper files?"]
      [:li "How should apportionment work be tagged so its AI savings can be seen?"]]]]})

(def general-liability
  {:title "AI and ALAE in general liability"
   :intro "Here defense cost and outcome trade off against each other. A cheaper defense changes which cases are worth fighting, and that may matter more than the savings on the bill."
   :line :gl
   :sections
   [[:section
     [:h2 "Where the hours are"]
     [:p "Written discovery, records review and depositions carry most of the bill. Motions matter less in hours and more in result."]]
    [:section
     [:h2 "What AI changes"]
     [:ul
      [:li "Discovery responses, records review and deposition digests take fewer hours."]
      [:li "Some small cases that settled because defending them cost too much become worth defending. The plaintiff's side has the same tools, so expect more claims, better written, as well."]
      [:li "Analytics on judges, venues and past verdicts can sharpen a reserve. They're weakest where cases are rare, which is where the money is."]]]
    [:section
     [:h2 "What to watch"]
     [:ul
      [:li "A reasonable demand within limits still needs a proper answer. A model that says fight isn't a defense to bad faith."]
      [:li "A low defense bill with rising settlements is a loss. Track them together."]
      [:li "Counsel's client is the insured. A payer's AI rules can't get in the way of the lawyer's own judgment."]]]
    [:section
     [:h2 "Questions we're still working on"]
     [:ul
      [:li "Do demands fall when both sides know defense got cheaper?"]
      [:li "What share of a panel's bills could move to flat fees by phase?"]
      [:li "Does AI-assisted early evaluation bring forward the first reserve change?"]]]]})

(def construction-defect
  {:title "AI and ALAE in construction defect"
   :intro "These cases have the most documents, the most parties and the biggest expert bills. AI can do a great deal with the first two and very little with the third."
   :line :cd
   :sections
   [[:section
     [:h2 "Where the money is"]
     [:p "Experts, testing and long multi-party depositions take a large part of the budget before anyone opens a document. On the legal side, the job file, the subcontracts, the insurance certificates and the defect list use up the hours."]]
    [:section
     [:h2 "What AI changes"]
     [:ul
      [:li "Matching each alleged defect to a scope of work, a subcontractor and a policy period is slow by hand and suits AI well."]
      [:li "Tenders and additional insured endorsements can be sorted in days, which gets more carriers paying sooner."]
      [:li "Job files that nobody could afford to read in full can now be read. That may add work as well as save it."]]]
    [:section
     [:h2 "What to watch"]
     [:ul
      [:li "In some states the clock starts before any lawsuit. " [:page/link :florida "Florida"] " gives a contractor 45 days to answer a notice of claim."]
      [:li "How carriers divide the defense can move more money than AI saves. Try " [:page/link :defense-share "sharing defense cost among carriers"] "."]
      [:li "Plans, photos and handwritten daily logs are where document tools fail most. Check a sample of those first."]
      [:li "A share of defense cost has to be explained. An allocation nobody can trace back to documents won't hold up."]]]
    [:section
     [:h2 "Questions we're still working on"]
     [:ul
      [:li "Could the parties share one AI-built document index, the way they share a depository?"]
      [:li "Who owns that index when a carrier leaves the case?"]
      [:li "Can expert cost come down if experts start from a sorted file?"]]]]})

(def florida
  "The state page. `aialae.views/florida-page` adds the numbers and the rules
  from the state data."
  {:title "AI and defense cost in Florida"
   :intro "Florida sets short deadlines and attaches money to them. An AI tool that saves ten hours is worth something. One that gets the answer in before the deadline can be worth a great deal more."
   :sections
   [[:section
     [:h2 "Three deadlines where speed pays"]
     [:div.scroll
      [:table.reading
       [:thead [:tr [:th "The deadline"] [:th "What's at stake"] [:th "What to have ready"]]]
       [:tbody
        [:tr [:td "Workers' comp: 30 days after the carrier gets a petition for benefits"] [:td "The claimant's lawyer's fee can't attach before then."] [:td "A read of the file good enough to pay or deny with confidence."]]
        [:tr [:td "Liability: 90 days after notice of a claim with enough evidence behind it"] [:td "Tendering the limits or the demand, whichever is less, shuts off a bad faith action."] [:td "Records reviewed, damages valued, coverage checked."]]
        [:tr [:td "Construction defect: 10 days to pass a notice of claim to subcontractors, 45 to answer it. Large associations get 30 and 75."] [:td "Who shares the repair and the defense."] [:td "Each defect matched to a trade, a contract and a policy."]]]]]
     [:p "Our calculators count hours and dollars, and they don't value a deadline met. That's a gap we want to fill."]]]
   :more
   [[:section
     [:h2 "What to run"]
     [:ul
      [:li "Florida lets a defending carrier recover from the others, but sets no formula. Compare three in " [:page/link :defense-share "sharing defense cost among carriers"] "."]
      [:li "Before trimming hours from a case with a comparative fault defense, try " [:page/link :settle-or-defend "defense savings against the settlement"] "."]]]
    [:section
     [:h2 "What we're still looking for"]
     [:ul
      [:li "Any figure for construction defect defense cost in Florida. We found none."]
      [:li "How often a chapter 558 claim ends before a lawsuit, and what it costs to get there."]
      [:li "Hours on real Florida files, with and without AI."]]]]})

(def method
  {:title "How the calculators work"
   :intro "Each calculator is a small data file. It lists the inputs, the formulas and the sentence that states the result. The page you see, the math it shows and the checks we run all come from that one file."
   :sections
   [[:section
     [:h2 "A formula looks like this"]
     [:pre [:code "{:id    bill-hourly\n :label \"Hourly bill with AI\"\n :unit  :usd\n :expr  (* hours-after rate)}"]]
     [:p "The unit isn't decoration. Before the site is built, every formula is checked the way a physics teacher would: hours times dollars per hour has to come out as dollars. A formula that adds dollars to hours stops the build."]]
    [:section
     [:h2 "What we check"]
     [:ul
      [:li "Every calculator is compared with answers worked out separately by hand."]
      [:li "Rules that must always hold are tried on hundreds of random cases. Carriers' shares add up to the whole bill. The payer's gain and the firm's gain add up to the same total under every fee."]
      [:li "The calculation tests run twice, in Clojure and again in the JavaScript your browser uses."]]]
    [:section
     [:h2 "What the numbers are not"]
     [:p "Starting values are made up so the page has something to show. They aren't benchmarks. Public averages exist for workers' comp in several states. For general liability there are only rough estimates by state, and we found no state figure for construction defect. See " [:page/link :rules "the rules page"] " and " [:page/link :florida "the Florida page"] ". Put in your own."]
     [:p "Nothing here is legal, actuarial or accounting advice. Entries on the rules page stay marked as drafts until an attorney has checked them."]]
    [:section
     [:h2 "Your numbers stay with you"]
     [:p "The calculators run in your browser. We don't receive what you type, and the site sets no cookies. A copied link carries your numbers inside it, so send it only to people who should see them."]]]})
