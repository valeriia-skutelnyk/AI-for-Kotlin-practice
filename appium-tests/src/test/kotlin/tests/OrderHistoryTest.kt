package tests

import io.qameta.allure.AllureId
import io.qameta.allure.Feature
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import rule.AppiumTestCase
import testdata.TestData

@Feature("Order history")
class OrderHistoryTest : AppiumTestCase() {
    @Test
    @DisplayName("Completed ride appears in order history")
    @AllureId("1006")
    fun testCompletedRideAppearsInOrderHistory() {
        step("Search a destination") {
            map.searchDestination(TestData.DESTINATION)
        }
        step("Order the Yellow tariff and wait for a driver") {
            map.selectAndOrderRide(TestData.YELLOW_RIDE_ID)
        }
        step("Complete the ride") {
            map.clickCompleteRide()
        }
        step("Return to the Order a ride screen") {
            map.returnHomeAfterCompletion()
        }
        step("Open order history") {
            drawer.openOrders()
        }
        step("Assert the completed ride route and price in order history") {
            orders.assertHistoryRoutes(
                mapOf(
                    TestData.FIRST_COMPLETED_ORDER_ID to "${TestData.PICKUP} → ${TestData.DESTINATION}",
                ),
            )
            orders.assertOrderPrice(TestData.FIRST_COMPLETED_ORDER_ID, TestData.YELLOW_PRICE_IN_HISTORY)
        }
    }
}
