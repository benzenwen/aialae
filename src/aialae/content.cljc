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

(def ^:private atticor-deck
  "https://www.sec.gov/Archives/edgar/data/2122505/000110465926137173/tm2631684d1_ex99-2.htm")

(def plaintiff-side
  {:title "How the other side makes money"
   :intro "A plaintiff's firm is paid a share of what it recovers. When it gets faster, it keeps the money. An hourly defense firm that gets faster loses it. Anyone paying for a defense needs to know what the other side does with the difference."
   :sections
   [[:section
     [:h2 "A rare look at the numbers"]
     [:p "Injury firms are private and don't publish their books. Atticor runs marketing, intake and back offices for a group of them, and it plans to go public by merging with a listed company. So its " [:a {:href atticor-deck} "investor presentation"] " is on file with the SEC. It gives this example of one firm's cases, on page 17."]
     [:div.scroll
      [:table.reading
       [:thead [:tr [:th "Atticor's example"] [:th "All paid cases"] [:th "Settled before a lawsuit"] [:th "After a lawsuit"]]]
       [:tbody
        [:tr [:td "Paid cases from 100 inquiries"] [:td "13"] [:td "9"] [:td "4"]]
        [:tr [:td "Average payment"] [:td "$32,308"] [:td "$20,000"] [:td "$60,000"]]
        [:tr [:td "Lawyers' share"] [:td "37%"] [:td "33%"] [:td "40%"]]
        [:tr [:td "Fee per case"] [:td "$11,954"] [:td "$6,600"] [:td "$24,000"]]]]]
     [:p "In the example, 20 of the 100 people who call sign up, and each costs $2,000 in marketing. The company's own injury firms paid more than twice that in September 2026, about $4,267 (page 45). Read all of this with care. The company calls the example illustrative, it isn't audited, and it was written to sell shares."]]
    [:section
     [:h2 "Where the fee goes"]
     [:p "Page 20 splits a typical firm's revenue: 30% marketing, 30% payroll, 10% other costs and 30% profit. Its firms' reported 2025 figures put payroll nearer 40% (page 42). The company estimates that AI could take on work worth 5.8% of revenue. Most of that is office work on cases. Lawyers' time is only 0.7 points of it."]
     [:p "That's a modest number. What matters is the plan for it, which is to reinvest in growth. Money a plaintiff's firm saves can buy more clients, and some of those clients are claims a carrier wouldn't otherwise have seen. " [:page/link :plaintiff-growth "Follow that money"] "."]]
    [:section
     [:h2 "What it means for the defense"]
     [:ul
      [:li "Most cases settle before defense counsel arrives, though the larger ones don't. The company says about 70% of its firms' settlements come before a lawsuit, so extra claims would reach adjusters first."]
      [:li "It tells investors that cost and pressure on the defendant rise as a case goes on. Time is part of the plaintiff's position, and a defense that answers early takes some of it away."]
      [:li "Claims executives have noticed. In a 2026 survey, more than 80% called AI on the plaintiff side a moderate or significant concern, and inaccurate exposure analysis was their top complaint about their own lawyers. See " [:page/link :rules "the rules and evidence"] "."]
      [:li "On one claim, a small change in the payment outweighs the whole saving on the defense bill. " [:page/link :who-gains "Try it with your numbers"] "."]]]
    [:section
     [:h2 "Outside money, on both sides"]
     [:p "In most states only lawyers can own a law firm. Investors own a separate service company instead, called a management services organization, and the firm pays it for marketing, technology and administration. Atticor says its charges aren't a share of legal fees. It also lists California, Colorado, Illinois and South Carolina as places where recent laws or opinions restrict this kind of investment."]
     [:p "Defense firms are trying the same structure. Wood Smith Henning & Berman announced one in October 2026 with " [:a {:href "https://www.charlesbank.com/news/wood-smith-henning-berman-announces-formation-of-mso-and-strategic-growth-investment-from-charlesbank-capital-partners/"} "money from Charlesbank"] ", partly to pay for technology. We've read only excerpts of that announcement. The two sides aren't in the same position, though. Carriers largely set what a defense firm can charge, so its investors can't count on fees growing with results. " [:page/link :defense-msos "See which defense firms are taking outside money"] "."]]
    [:section
     [:h2 "What nobody has shown yet"]
     [:ul
      [:li "Whether AI raises settlements. Companies that sell these tools say so, and we found no independent study."]
      [:li "How many extra clients bring new claims, and how many just change firms."]
      [:li "Whether these numbers hold beyond injury cases. The presentation doesn't cover construction defect, and it assumes a much lower share, about 19%, in workers' comp."]]
     [:p "This page explains how a business works. It isn't investment advice."]]]})

(def defense-msos
  "Words around the tracker. `aialae.views/msos-page` adds the entries."
  {:title "Insurance defense MSO tracker"
   :intro "In most states investors can't own a law firm. They can own the company that runs its technology, billing and hiring, called a management services organization, or MSO. Here is who has done that with insurance defense firms, and who is reported to be next."
   :sections
   [[:section
     [:h2 "What it could mean for defense cost"]
     [:p "This is our reading. We found no study of what these deals do to defense bills or results."]
     [:ul
      [:li "The firm pays the MSO a fee. That is the firm's overhead, so it shouldn't appear on a claim's bill. Carriers could still feel it when rates are negotiated."]
      [:li "Carriers largely set what a defense firm can charge. Investors then need more volume, lower cost per case or a different kind of fee, and AI is part of all three."]
      [:li "Under hourly billing, time saved is revenue lost. A firm with investors has more reason to ask for fixed fees. Try " [:page/link :savings-split "who keeps the savings"] " before agreeing to one."]]]
    [:section
     [:h2 "Questions for a carrier to ask"]
     [:ul
      [:li "Does anyone outside the firm share in its revenue, and how is the MSO's fee set?"]
      [:li "Who at the MSO can see claim files?"]
      [:li "Do the same investors own a business that sells to carriers, or one that works for claimants?"]
      [:li "Will the lawyers on our files still be there in three years?"]]]
    [:section
     [:h2 "How we fill this in"]
     [:p "The stage shown is the latest dated news we found. We call a deal announced or closed only when a party to it says so. We leave out plaintiffs' firms, which have " [:page/link :plaintiff-side "their own page"] ", and corporate firms."]
     [:p "Houlihan Lokey, an investment bank, also says it is selling an insurance defense firm it calls Project Black Letter. It doesn't name the firm, so it isn't in the table."]
     [:p "This page isn't investment advice, and being listed here says nothing about the quality of a firm's work."]]]})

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
