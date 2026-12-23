# AIALAE.com

Calculators and notes on what AI does to allocated loss adjustment expense
(ALAE), the cost of defending insurance claims, in workers' comp, general
liability and construction defect.

It's a static site. There is no server and nothing a visitor types is sent anywhere.

## Run it

You need Java, the Clojure CLI and Node.

```sh
npm install
npm test            # Clojure tests
npm run test:js     # the calculation tests again, in JavaScript
npm run build       # writes the whole site to dist/
npm run dev         # then open http://localhost:8080 (run build once first)
```

Every push to `main` is tested, built and put online with GitHub Pages
(`.github/workflows/site.yml`). Links start at `/`, so the site needs its own domain
or subdomain, not a subfolder. The domain is set in the repository's Pages settings.
`npm run preview` also writes `preview/index.html`, the whole site in one file.

## How it fits together

| Where | What |
|---|---|
| `src/aialae/schema.cljc` | The shape of all the data. Start here. |
| `resources/calculators/*.edn` | One file per calculator |
| `resources/content/rules.edn` | Laws, cases, carrier rules and studies, each with a source |
| `resources/jurisdictions/*.edn` | ALAE by state: published figures, NAIC results and state rules |
| `src/aialae/jurisdiction.cljc` | Splits defense cost out of the NAIC's combined claim expense. Its shapes are in `jurisdiction/schema.cljc`. |
| `src/aialae/expr.cljc` | The formula language: value, unit check, readable form |
| `src/aialae/engine.cljc` | Runs a calculator on what someone typed |
| `src/aialae/state.cljc` | Events in, next state and effects out |
| `src/aialae/views.cljc` | Pages as hiccup, used by both the build and the browser |
| `src/aialae/app.cljs`, `build/aialae/site.clj` | The only code with side effects |

## Add a calculator

1. Write `resources/calculators/your-name.edn`. Copy the closest existing one.
2. Add it to the list in `src/aialae/catalog.cljc` (one line for Clojure, one for ClojureScript).
3. Work out an example by hand and add it to `test/aialae/golden_test.cljc`.

The page, its share links, the "Show the math" section, the sensitivity table and
the summary text all come from the data file.

Formulas are prefix EDN over inputs and other formulas, in any order:

```clojure
{:id bill-hourly :label "Hourly bill with AI" :unit :usd :expr (* hours-after rate)}
```

- Operators: `+ - * / min max`, and `sum largest rows` to reduce a table column.
  `<` and `>` are for the `:when` of a conclusion.
- `tasks/hours` is a column of the `tasks` table. Arithmetic on it runs row by row.
- Units: `:usd :hours :months :usd-per-hour :usd-per-month :usd-months :percent :count`.
  Every formula's unit is inferred and has to match the one it declares, or the
  tests and the build fail.
- Percentages are stored as fractions, so 40% is `0.4`.
- A value that can't be worked out is `nil` and shows as "n/a". User input never throws.

## The zoom

`/zoom/` flies from the US economy to one billed hour. `resources/zoom/levels.edn`
lists the levels, `src/aialae/zoom.cljc` turns them into positions (pure), and
`src/aialae/zoom/view.cljc` draws them. The case at the bottom is an ordinary
calculator, `resources/calculators/zoom.edn`.

A band's height is always its money, at one scale for everything on screen. Each
level says whether it's `:published`, our `:estimate`, a made-up `:example` or the
visitor's own `:case`. Keep that honest when you add one.

## Rules entries

`:rule/read` is `:primary` only when someone has read the source itself.
`:rule/review` stays `:draft` until an attorney has checked the entry. The page
currently says that all of them are drafts, so change that note in
`views/rules-page` when it stops being true.

`:rule/state` groups the page. `:rule/status` is only for a proposal or a dead
bill, and it replaces the kind label, so neither is ever shown as law.

## State data

- `:figure/definition` says what a number counts. Never compare two figures whose definitions differ.
- `:figure/how` is `:worked-out` when the arithmetic is ours, and a test repeats that arithmetic.
- The NAIC, WCIRB and others reserve their rights. Keep to short excerpts, credit them, and show the NAIC's `:disclaimer` with its numbers.
- The Florida page (`views/florida-page`) shows Florida's figures and every Florida entry in `laws.edn`.

## Fonts

Besley and Public Sans, served from `public/fonts` under the SIL Open Font License.
