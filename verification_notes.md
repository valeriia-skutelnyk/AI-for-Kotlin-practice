# Verification notes: MOB-1006

## What was verified
- Test: `OrderHistoryTest.testCompletedRideAppearsInOrderHistory` ("Completed ride appears in order history"), case MOB-1006, `@AllureId("1006")`.
- Branch `main`, commit `ed613ee` ("Add MOB-1006 completed ride order history test"), pushed to `mine/main`. Plan: `automation_plan.md` (MOB-1006 version).

## Safety preflight
- `git status --short`: no modified tracked files; only untracked skills, plan templates, plan copies, `tc103/`, `tc103_review.md`.
- `git diff 316e237 ed613ee --stat`: 3 files, 50 insertions, 0 deletions. No build scripts, dependencies, workflows, executable scripts, network or filesystem access, or secrets in the diff.

## Check 1 - run
- Command: `bash ./scripts/run-suite.sh` (unfiltered, fresh run on emulator-5554 with fake-api and Appium running).
- Result: `BUILD SUCCESSFUL in 3m 5s`. JUnit XML: 3+1+2+1 = 7 tests, `skipped="0" failures="0" errors="0"`.
- `suite-run.log:77`: `OrderHistoryTest > Completed ride appears in order history PASSED`. Total 7 = 6 baseline + 1 new.

## Check 2 - diff
- Files read in full: `actions/MapActions.kt` (+6), `testdata/TestData.kt` (+4), `tests/OrderHistoryTest.kt` (new, 40 lines).
- Clean: only additions (`clickCompleteRide()`, `YELLOW_RIDE_ID`, `FIRST_COMPLETED_ORDER_ID`, the new class). No shortened wait, removed assertion, changed existing helper, `Thread.sleep` or retry.

## Check 3 - assertions
| Plan expected result | Test assertion |
|---|---|
| New ride listed in history | `orders.assertHistoryRoutes(mapOf(FIRST_COMPLETED_ORDER_ID to ...))` waits on `OrderHistoryPage.title` and reads `order_route_4`; it fails if the entry is absent |
| Route matches pickup and destination | same call, expected `"${TestData.PICKUP} → ${TestData.DESTINATION}"` |
| Price is 29.70 EUR | `orders.assertOrderPrice(FIRST_COMPLETED_ORDER_ID, TestData.YELLOW_PRICE_IN_HISTORY)` |
- Deviation: plan row names `assertHistoryPrices(mapOf(4 to ...))`; the test uses `assertOrderPrice(4, ...)` as the lesson requires. Same check (text of `order_price_4`). Accepted.
- Seeded order 1 has the same route and price, so assertions use id 4 only. A controlled red probe: none exists (no sandbox state breaks order history for a completed ride), so none was invented.
- Known limit: id 4 comes from `fake-api` `RideStore` (reset sets the counter to 4), not from the UI; recorded as a risk in the plan.

## Check 4 - allowed files
- Plan allows: `tests/OrderHistoryTest.kt`, `actions/MapActions.kt`, `testdata/TestData.kt`.
- Changed: exactly those three. Nothing under `app/`, `fake-api/`, `rule/DriverFactory.kt`, `pages/VariantLocator.kt`, `.github/workflows/`, `package.json`, `package-lock.json` or `scripts/` (all in `AI_POLICY.md` / `scripts/protected-paths.txt`).
- Verdict: within scope.

## Check 5 - coverage
| Case step | Test step |
|---|---|
| Signed in, no active ride | default `startAuthorized`, sandbox reset in `AppiumTestCase` (precondition, not a step) |
| Enter destination | `map.searchDestination(TestData.DESTINATION)` |
| Select Yellow, tap Order, wait for driver | `map.selectAndOrderRide(TestData.YELLOW_RIDE_ID)` (waits for driver found) |
| Complete the ride | `map.clickCompleteRide()` |
| Return to "Order a ride" | `map.returnHomeAfterCompletion()` |
| Open order history | `drawer.openOrders()` |
| Expected results | final step: route and price for id 4 |
- Gaps: none. Disposition: covered. `RideAndHistoryE2ETest` (1003) is not equivalent: it checks seeded history only.

## Verdict
Accept. Decided by Valeriia (author of the generation and verification). Independent review is a separate step.
