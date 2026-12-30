# Decisions

Judgment calls made while building the site, newest first. Each one can be reversed. If you disagree with one, [open an issue](https://github.com/benzenwen/aialae/issues).

## 2026-12-30

- **The walkthrough at `/deals/` is live but unlisted.** It turns a debate between two AIs into nine steps with sliders, charts and a set of yes or no questions. Search engines are asked to skip it and the front page doesn't link to it yet.
- **It gives the same answers as the front page for the same case.** A test compares the two. The walkthrough adds one thing: hours saved that no other work fills.
- **When the price resets, we assume the client takes all the savings** and the firm goes back to its old profit. A real reset could be kinder or harsher.
- **How much faster work gets on an hourly bill is a guess the reader makes.** We found nobody who has measured it, and the client's case for a new deal turns on it.

- **The front page is now one short page about alternative fee arrangements.** It's written for managing partners who don't work with numbers all day and for the clients who pay them. The version before it is commit 007f440, meant to be tagged v0.1.
- **One slider carries the message.** Move how long the case takes, and see who gains and who pays under an hourly, a flat and a shared fee. The numbers are made up and chosen to be easy to follow.
- **It says out loud that hourly looks cheapest to the client when AI saves time.** A careful client will see that in the table. The answer is that an hourly bill gives the firm no reason to find the time.
- **The shared fee starts with the client getting 25% of the savings, not half.** An even split can leave the firm no better off for being faster, so our first version overclaimed. The firm gains only when the client's share is below what an hour costs the firm divided by its rate. The page now shows that number.
- **Overruns are still split evenly.** With the example numbers, that covers the firm's cost for the extra hours and leaves no profit on them. The two shares are separate inputs.
- **The $100 an hour cost is made up,** and the page says what it leaves out: the price of AI, and hours that sit idle.
- **It doesn't sell flat fees as the answer.** One long case can sink a flat fee, so the page suggests a flat fee for the predictable part and a shared one for the rest.
- **It speaks to both sides and names each side's risk:** the long case for the firm, corner-cutting for the client.
- **Plain names first.** "Shared fee" is our name for what lawyers often call a collar.
- **The notebook moved to `/inside/`,** unlisted, with a tag asking search engines to skip it. `robots.txt` doesn't mention it, because that would announce the address. Old links forward, including shared calculator links.
- **Kentucky's ban comes from excerpts.** We read the Florida Bar opinion that discusses it, not the Kentucky case itself.

## 2026-12-23

### The message

- **The headline now points at the outcome.** It was "AI will cut defense hours. Who keeps the money?" It is now "AI will cut defense hours. The bigger money is in the outcome." Claims executives put defense at about a quarter of what a lawsuit costs, and they rank bad exposure analysis as their top complaint, with billing fifth. A site only about the fee would be arguing over the smaller part.
- **The home page opens with "Who pays, who gains."** "Who keeps the savings" is still here, second in the list.
- **The site stays neutral.** Each calculator shows what every side gains or loses, including the defense firm's lost fees. It doesn't argue for either side of the bar.

### The calculators

- **The payment doesn't change by default.** AI vendors say it raises settlements. We found no independent study, so the starting number is zero, and the page shows the size of change that would erase the saving.
- **"Who pays, who gains" starts at $20,000 of defense beside a $60,000 payment.** The payment and 40% fee are one company's example of a litigated case. The defense figure was chosen to match the survey's 25/75 split. They're examples, not averages.
- **Plaintiff firms start with 5.8% of fees freed.** That is Atticor's own estimate, and most of it is office work. It isn't a claim about lawyers' hours.
- **Marketing cost starts at $4,267 a client, not $2,000.** Atticor's example uses $2,000, but the same presentation says its injury firms paid $4,267 in September 2026. The higher number brings in fewer claims, so it's the more cautious start.
- **A quarter of extra cases are treated as new claims.** We made that number up. The page says so, and says that it matters most.
- **"Defense savings against the settlement" has a new input** for a change in the expected payment, starting at zero.

### Sources

- **We cite Atticor's investor presentation, though its slides are marked confidential.** The company filed it with the SEC, so it's public. We use its facts, link to it and don't copy its slides. Every figure is attributed, because the presentation is unaudited and written to sell shares.
- **We don't use its gap between settlements before and after a lawsuit as an effect of suing.** Bigger cases are likelier to reach a lawsuit.
- **The evidence entry on who pays for AI now cites the 2026 CLM study itself,** which we read, instead of a report about it.

### States

- **Every state with at least one rule gets a page, made from the data.** Only Florida has words written for it. A short page that says what's missing seemed more useful than no page.
- **The overview compares one number, workers' comp claim expense against losses.** One report gives it for many states under one definition. The other figures we have can't be compared fairly, so they stay on each state's page.
- **Estimates from NAIC data appear for Florida and ten more states** (Georgia, Louisiana, Massachusetts, New Jersey, North Carolina, Ohio, South Carolina, Tennessee, Virginia and Washington). The site's owner chose to publish them with the NAIC's warning beside each one. The NAIC reserves its rights over the data. A test keeps the warning attached and keeps other states' estimates off the site.
- **They aren't in the overview table.** They measure defense cost, while the table compares all claim expense. Side by side they would mislead.
- **AI rules cover all 50 states and D.C., searched at least once.** An entry has to be a binding rule, a live proposal, a bar opinion that affects billing, or a case that changes what a claims team should do. Ten states had nothing that qualified, so the overview lists them with what turned up.
- **Most state entries rest on excerpts or articles.** 41 of the 48 AI entries added or changed today are marked that way. Many official sites refuse automated reading, and we didn't use mirrors to get around them.
- **Health-only AI laws are left out.** We saw no sign that they reach comp or liability claims.
- **Discovery cases are in,** because they affect AI summaries sent to experts and claimants' chatbot use.
- **Matching insurance bulletins are one entry.** About 28 states adopted roughly the same text. The exceptions are Illinois, Pennsylvania and Nevada.
- **Many statutes were read as quoted in federal court opinions.** The source label names the opinion, and the entry says we read only reports of the law. A federal court's guess at state law is called a prediction. We took the states whose rules we could read or corroborate, so Connecticut, Minnesota and Indiana have one each.
- **An entry counts as read when we read the law itself,** even if one sentence rests on a report. The entry says which.
- **Oregon's "defense legal costs" are filed as defense lawyers' fees,** because the state contrasts them with claimants' fees. They may include other legal costs.
- **Washington and Ohio show no workers' comp cost.** Comp there runs through a state fund, so figures from the small private market would mislead.
- **State pages are published before an attorney reviews them.** Each carries a draft notice and says whether we read the source or only a report about it.

### The MSO tracker

- **It covers insurance defense only.** Plaintiffs' firms and corporate firms are left out.
- **A deal counts as announced or closed only on the word of a party to it.** News from unnamed sources or a banker is labeled "reported" in the table, and a test enforces the rule.
- **Firms only reported to be looking for money are listed.** That's useful to carriers, but it's softer news, so each entry says what isn't public. Kelley Kronenberg rests on one bank's report.
- **Wood Smith's $700 million value is shown as reported.** Neither side has confirmed it.
- **Five of the nine news items rest on search excerpts.** Business Wire, PitchBook, Yahoo Finance and Law.com couldn't be read from here. The page says so item by item.

### The menu

- **The three lines of business moved into a menu,** like the states, to make room for the page on plaintiff firms.

### Not changed

- The About page. The site's owner is writing it.
- The zoom page, which is still in review.
