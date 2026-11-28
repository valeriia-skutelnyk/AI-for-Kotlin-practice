# Fragility review: Appium test layer

Scope: `appium-tests/src/test/kotlin` (Appium only). Audit by an AI agent in read-only mode; findings verified by Valeriia against the code on 2026-11-29. Current suite: 7 tests (1000-1006).

## Findings

| # | Pattern | Location | Code | Verdict |
|---|---|---|---|---|
| 1 | 3 Missing wait (dormant) | `actions/MapActions.kt:94-99` | `Device.pullDownToRefresh()` then `MapPage.ridesList.waitFor(20)` | Confirmed. `waitFor` waits for visibility (`pages/Element.kt:35-39`); the list is already visible, so nothing waits for the refresh. The code comment admits the spinner may be missed. No current test calls it. |
| 2 | 4 Weak assertion (dormant) | `actions/RegionActions.kt:11-14` | `assertTrue(MapPage.regionBanner.waitFor().isDisplayed, ...)` | Confirmed. `waitFor` returns only after visibility, so `isDisplayed` cannot be false; the assertion is tautological and checks only that the container appeared. |
| 3 | 4 Weak assertion (dormant) | `actions/RegionActions.kt:19-22` | `assertTrue(MapPage.regionBanner.waitForGone(), ...)` | Confirmed. `waitForGone` returns true or throws (`pages/Element.kt:41-44`), so `assertTrue` is redundant. |
| 4 | 5 Navigation-only (watch item) | `tests/PasskeyPromoTest.kt:31-38` -> `actions/OnboardingActions.kt:133-136` (test 1005) | `PasskeyPage.createButton.click(); GeoPage.title.waitFor()` | Confirmed as weak: the only check is that the Geo title is visible, no assertion. The case expectation is exactly "continues to location onboarding", so the finding is a watch item, not a defect. |
| 5 | 3 Missing wait (hypothesis) | `actions/MapActions.kt:17-18` | `assertEquals(expected, MapPage.pickupField.text, "pickup location")` | Not confirmed. `.text` waits for visibility, not content; whether the app resolves the pickup asynchronously was not checked (`app/` not read). Not used for a criterion. |
| 6 | ~~5 Navigation-only~~ | ~~`tests/PasskeyPromoTest.kt:14-26` (test 1004)~~ | ~~`onboarding.skipPasskeyToGeo()`~~ | False positive. The test has a separate step asserting the promo title copy (`assertPasskeyPromoTitle`, `OnboardingActions.kt:121-123`), so it is not navigation-only. The final check is still presence only; kept as an edge case for criterion 5. |

## Clean audit statements

- Pattern 1 (`Thread.sleep`, fixed delays): no instance. Search `grep -rn 'Thread.sleep' appium-tests/src` is empty; the agent's wider search over `delay(`, `sleep`, `TimeUnit`, `Duration`, `implicitlyWait` found only explicit-wait infrastructure in `pages/Element.kt` and process/session timeouts in `rule/ConditionControl.kt:57` and `rule/DriverFactory.kt:118, 154`.
- Pattern 2 (index or positional locators): no instance. Search `grep -rn '\.get([0-9])\|\[[0-9]\]' appium-tests/src/test/kotlin` returns only `groupValues[n]` regex accesses in `rule/FailureDigest.kt:116, 200, 201`; every locator is `AppiumBy.id(testTag)` (`pages/Element.kt:33`). Low-severity note: `support_faq_item_N` (`pages/SupportPage.kt`) encodes list position in the tag.

## Review criteria

### 1. Fixed delays
- Check: Flag any fixed-duration pause (`Thread.sleep`, hard-coded delays) in test code.
- Reason: Fixed pauses race against the environment: they fail on slow runs and waste time on fast ones.
- Exception: None in Appium test logic; setup utilities outside test logic require separate evidence and review.
- Status: preventive - no current instance found.

### 2. Index-based locators
- Check: Flag any locator that selects by position (`findElements(...)[n]`, `.get(n)`, XPath with an index) instead of a `testTag` id through `Element`.
- Reason: A position changes with list order, banners or new entries, so the test taps the wrong element or nothing.
- Exception: A testTag id that contains a number identifying data (for example `order_price_$id`) is allowed; a tag that encodes list position (`support_faq_item_N`) needs a note.
- Status: preventive - no current instance found.

### 3. Missing waits
- Check: Flag an interaction or a text read right after navigation or a click when only visibility of an already visible element is awaited, so the new state is not awaited (for example `pullToRefresh`).
- Reason: `Element.waitFor` waits for visibility, not for content or change, so a read can return the previous state and pass or fail by timing.
- Exception: A wait on an element that appears only in the new state is sufficient; `retryClick` is allowed only with a cited failure artifact (`AGENTS.md`).
- Traces to: finding 1 (dormant). Finding 5 is an unconfirmed hypothesis and is not used as evidence.

### 4. Weak assertions
- Check: Flag a business action whose only check is visibility or presence (`isDisplayed`, `isPresent`, an `assertTrue` on `waitFor()` or `waitForGone()`), and any no-wait `isPresent()` used as an absence proof.
- Reason: Presence shows that something is on screen, not that the action produced the right result, and `assertTrue` on a wait that already guarantees the condition can never fail.
- Exception: Visibility is acceptable when it is the stated requirement of the case.
- Traces to: findings 2 and 3 (dormant).

### 5. Navigation-only tests
- Check: Flag a test whose last step only waits for or opens a screen, with no assertion on the result of the action named in the title.
- Reason: It proves the path did not crash, not that the action worked, and stays green when the feature is broken.
- Exception: When the case expectation is the screen transition itself (test 1005, "continues to location onboarding"), a title wait is accepted but recorded as a watch item.
- Traces to: finding 4; finding 6 is a false positive for this criterion (edge case).

## Routing note
Flakiness that appears only in CI (parallel runs, environment state) is recorded for investigation and not handed to AI as an in-code fix.
