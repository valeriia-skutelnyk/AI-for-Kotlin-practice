# Page object model

Paths below are relative to `appium-tests/src/test/kotlin/` unless they start
with `AGENTS.md`, `AI_POLICY.md` or `scripts/`. Claims were checked against the
files as read in the current working tree.

## Role of pages

**What a page owns.** `AGENTS.md:63` defines `pages/` as "singleton `Element`
catalogs. Pages contain no assertions." Each page is a Kotlin `object` holding
`Element` values, for example `object PhoneLoginPage` (`pages/PhoneLoginPage.kt:4`)
and `object MapPage` (`pages/MapPage.kt:4`). Interactions, flows, waits and
assertions belong to `actions/` (`AGENTS.md:64`).

**How `Element` is built.** `Element` takes a Compose `testTag` and an optional
per-element default timeout (`pages/Element.kt:26-29`):

```kotlin
class Element(
    val testTag: String,
    private val defaultTimeoutSec: Long = 10,
) {
```

The only locator strategy is `AppiumBy.id(testTag)` (`pages/Element.kt:33`):
`private fun by(): By = AppiumBy.id(testTag)`. The KDoc says the tag is exposed
to UiAutomator2 as resource-id because the app sets `testTagsAsResourceId = true`
(`pages/Element.kt:17-18`; the app side refers to it in `app/src/main/java/com/sandbox/qa/ui/TestTagWindow.kt:7, 12`; where it is set on the root is not inspected). Every operation resolves the element fresh through
`DriverFactory.current()` (`pages/Element.kt:30-31`, KDoc at `:20-22`), so
`Element` stores no `WebElement` handle.

**Prohibited locators.** `AGENTS.md:68-69` says: "Use Compose `testTag` resource
IDs through `AppiumBy.id`. Do not use text XPath locators." `AI_POLICY.md:33`
adds a check: `grep -rn 'AppiumBy\|By\.' appium-tests/src` must match only
`pages/Element.kt`. `AGENTS.md:22-23` also forbids editing `pages/VariantLocator.kt`
or adding fallback locator attempts (listed in `scripts/protected-paths.txt`).
`AGENTS.md:69-70` and `AI_POLICY.md:32` prohibit `Thread.sleep`.

**Operations and how each one locates or waits**

| Operation | Locates / waits | Source |
|---|---|---|
| `waitFor(timeoutSec = defaultTimeoutSec)` | `locate`: `WebDriverWait` + `visibilityOfElementLocated(by())`; returns the `WebElement` | `pages/Element.kt:35-39` |
| `click(timeoutSec)` | `locate(timeoutSec).click()`, so a visibility wait first | `pages/Element.kt:46-48` |
| `sendKeys(text, timeoutSec)` | `locate(timeoutSec).sendKeys(text)` | `pages/Element.kt:74-79` |
| `clear(timeoutSec)` | `locate(timeoutSec).clear()` | `pages/Element.kt:82-84` |
| `text` (property) | `locate(defaultTimeoutSec).text`; it takes no timeout argument, so only the element's own default applies | `pages/Element.kt:86-87` |
| `waitForGone(timeoutSec)` | Different condition: `invisibilityOfElementLocated(by())`; returns the Boolean result of `until`; that it throws on timeout is Selenium behavior, not visible in this repository (UNVERIFIED) | `pages/Element.kt:41-44` |
| `retryClick(timeoutSec, message)` | No `locate` and no visibility wait: `FluentWait` polling every 300 ms, calling `driver.findElement(by()).click()` and ignoring only `NoSuchElementException`, `StaleElementReferenceException` and `ElementClickInterceptedException` | `pages/Element.kt:57-72` |
| `isPresent()` | No wait: `driver.findElements(by()).isNotEmpty()` | `pages/Element.kt:89-90` |

Two points where the code differs from its own comment:

- The class KDoc says "Every operation waits for visibility first, except
  [isPresent]" (`pages/Element.kt:22-24`). By the code, `waitForGone` waits for
  invisibility (`:44`) and `retryClick` waits only for a successful
  `findElement().click()` (`:68-71`). The comment is imprecise; the code is the
  source of truth.
- `retryClick` is documented as "Deliberately narrow" (`pages/Element.kt:53`).
  `AGENTS.md:70` allows only "narrowly justified `retryClick` calls", and
  `AI_POLICY.md:34` requires evidence before adding one.

## No asserts rule

**Rule.** `AGENTS.md:63` states "Pages contain no assertions" and `AGENTS.md:64`
assigns "interactions, flows, waits and assertions" to `actions/`. `AGENTS.md:80`
separately says API `tests/` hold "scenarios and assertions"; the corresponding
rule for the Appium `tests/` layer (`AGENTS.md:65`) only says "JUnit scenarios
written as named Allure steps".

**Code observed.** A search of `pages/` for `Assertions` or `assert` finds only
two comment lines, no calls: `pages/Element.kt:54` ("assertion errors" in the
`retryClick` KDoc) and `pages/MapPage.kt:31` ("so tests assert presence rather
than text"). Assertion calls appear in `actions/`, for example
`assertEquals(expected, MapPage.pickupField.text, "pickup location")`
(`actions/MapActions.kt:18`) and
`assertFalse(MapPage.removedSearchButton.isPresent(), "Find offers button should not exist")`
(`actions/MapActions.kt:70`). `Element` exposes `text`, `isPresent()` and
`waitFor()` (a `WebElement`) as raw values that callers can assert on, for
example `MapPage.rideOption(rideId).waitFor().isEnabled` is asserted in
`actions/MapActions.kt:129` and `:140`.

**Benefit.** Because pages only return elements and values, each assertion sits
next to its message and expected value in an action, for example
`"ride $rideId price"` (`actions/MapActions.kt:44`). That one-place
placement is an observation about the current code; the repository does not state
a further rationale (UNVERIFIED).

## Example from this repo

`OrderHistoryPage` (`pages/OrderHistoryPage.kt`, whole file, 14 lines).

**Element declarations** (`pages/OrderHistoryPage.kt:5-9`):

```kotlin
val title = Element("orders_title")
val ordersList = Element("orders_list", defaultTimeoutSec = 15)
val backButton = Element("orders_back_button")

val errorLabel = Element("orders_error", defaultTimeoutSec = 15)
```

`title` and `backButton` use the 10-second default (`pages/Element.kt:28`);
`ordersList` and `errorLabel` override it to 15.

**Dynamic locator factory** (`pages/OrderHistoryPage.kt:11-13`):

```kotlin
fun orderPrice(orderId: Int) = Element("order_price_$orderId", defaultTimeoutSec = 15)

fun orderRoute(orderId: Int) = Element("order_route_$orderId", defaultTimeoutSec = 15)
```

Each call builds a new `Element` whose testTag embeds the order id. `MapPage`
uses the same pattern for per-ride elements: `fun ridePrice(rideId: Int) =
Element("ride_price_$rideId", defaultTimeoutSec = 15)` (`pages/MapPage.kt:40`).

**Screen readiness.** The page declares no readiness method. Callers decide:
`OrderActions` begins every history check with `OrderHistoryPage.title.waitFor(15)`
(`actions/OrderActions.kt:11, 18, 26, 34, 39`), so `title` acts as the readiness
marker for that screen. `MapActions.awaitReady()` does the same for the map
screen by waiting on `pickupField`, `destinationField` and `pullToRefresh`
(`actions/MapActions.kt:11-15`), and `OnboardingActions` starts with
`PhoneLoginPage.title.waitFor()` (`actions/OnboardingActions.kt:25, 39`).
`OrderHistoryPage.ordersList` is declared, but a search of `appium-tests/src/test/kotlin`
found no use outside `pages/`. Why it exists is UNVERIFIED.

## How actions use pages

`MapActions` (`actions/MapActions.kt`) is an `object` that imports
`pages.MapPage` and `pages.Device` (`actions/MapActions.kt:6-7`) plus JUnit
`assertEquals`, `assertFalse` and `assertTrue` (`:3-5`). `pages.Device` was not
inspected; `Device.hideKeyboard()` and `Device.pullDownToRefresh()` are only
cited as called (`:28`, `:96`).

**Page catalog used for interactions.**

```kotlin
fun replacePickup(text: String) {
    MapPage.pickupField.clear()
    MapPage.pickupField.sendKeys(text)
    Device.hideKeyboard()
}
```
(`actions/MapActions.kt:25-29`)

**Where it waits.** The screen-readiness wait is `awaitReady()`, which waits on
three elements, the first two with a 20-second override (`:11-15`). Flows reuse
it: `searchDestination` calls `awaitReady()`, types, then
`MapPage.ridesList.waitFor()` (`:32-37`). Waits after actions confirm the next
state, for example `selectTariff` clicks and then
`MapPage.rideSelected(rideId).waitFor()` (`:143-146`), and `retrySearch` clicks
Retry and then waits for `ridesList` (`:90-93`). The comment at `:97-98` says
the transient spinner is not waited for on a normal refresh. The `Element`
operations `waitForGone` and `retryClick` are not used in `MapActions`;
`retryClick` is used in `actions/DrawerActions.kt:16, 22, 32` and
`actions/DriverActions.kt:23`.

**Where it asserts.**

- Text value: `assertEquals(expected, MapPage.pickupField.text, "pickup location")`
  (`:18`).
- Absence via the no-wait probe:
  `assertFalse(MapPage.ridesList.isPresent(), "tariffs should wait for a real destination")`
  (`:74`).
- Enabled state after a wait:
  `assertFalse(MapPage.rideOption(rideId).waitFor().isEnabled, ...)` (`:128-131`).
- Wait and assertion mixed in one action: `completeRide` clicks, then asserts
  `"Ride completed"` and the price (`:192-196`); `cancelRide` clicks, asserts
  `"Ride cancelled"`, then waits for `ridesList` (`:198-202`).
- Some methods named `assert*` only wait, for example
  `assertRideOptionShown` calls `MapPage.rideOption(rideId).waitFor()` with no
  `assert` call (`:118-121`), so the name alone does not tell whether a JUnit
  assertion runs.

`OrderActions` (`actions/OrderActions.kt`) follows the same shape: wait on
`OrderHistoryPage.title`, then `assertEquals` on `OrderHistoryPage.orderPrice(id).text`
(`:10-14`), and `returnToRideForm()` crosses screens by clicking
`OrderHistoryPage.backButton` and waiting on `MapPage.destinationField` and
`MapPage.pullToRefresh` (`:43-47`).
