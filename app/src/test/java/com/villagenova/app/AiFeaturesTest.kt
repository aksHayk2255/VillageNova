package com.villagenova.app

import com.villagenova.app.data.local.CustomerBrowsingSignals
import com.villagenova.app.data.local.InMemoryCustomerActivityTracker
import com.villagenova.app.data.local.SeedDataSource
import com.villagenova.app.data.model.AiChatMessage
import com.villagenova.app.data.model.AiChatResponse
import com.villagenova.app.data.model.AiTranslation
import com.villagenova.app.data.model.AiImageAssessment
import com.villagenova.app.data.model.AiRecommendationSection
import com.villagenova.app.data.model.AiRecommendationsResult
import com.villagenova.app.data.model.ChatSender
import com.villagenova.app.data.model.GeneratedProductDescription
import com.villagenova.app.data.model.ListingStatus
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.model.SellerOrder
import com.villagenova.app.data.model.UserProfile
import com.villagenova.app.data.model.UserRole
import com.villagenova.app.data.remote.StubRemoteDataSource
import com.villagenova.app.data.repository.AiRepository
import com.villagenova.app.data.repository.AuthRepository
import com.villagenova.app.data.repository.DefaultMarketplaceRepository
import com.villagenova.app.data.repository.InMemoryCartRepository
import com.villagenova.app.data.repository.SellerRepository
import com.villagenova.app.navigation.VillageNovaRoute
import com.villagenova.app.viewmodel.AiAssistantViewModel
import com.villagenova.app.viewmodel.HomeViewModel
import com.villagenova.app.viewmodel.SellerProductFormViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AiFeaturesTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSellerAuthRepository : AuthRepository {
        private val _currentUser = MutableStateFlow<UserProfile?>(SeedDataSource.defaultSellerProfile)
        override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()
        override suspend fun restoreSession(): UserProfile? = _currentUser.value
        override suspend fun getRememberedIdentifier(): String = ""
        override suspend fun isRememberMeEnabled(): Boolean = false
        override suspend fun signIn(identifier: String, password: String, rememberMe: Boolean) =
            Result.success(SeedDataSource.defaultSellerProfile)
        override suspend fun register(
            fullName: String,
            identifier: String,
            village: String,
            district: String,
            password: String,
            role: UserRole
        ) = Result.success(SeedDataSource.defaultSellerProfile)
        override suspend fun requestPasswordRecovery(identifier: String) = Result.success("")
        override suspend fun signOut() { _currentUser.value = null }
    }

    private class FakeSellerRepository : SellerRepository {
        val savedProducts = mutableListOf<Product>()
        private val _products = MutableStateFlow<List<Product>>(emptyList())
        override val products: StateFlow<List<Product>> = _products.asStateFlow()
        private val _orders = MutableStateFlow<List<SellerOrder>>(emptyList())
        override val orders: StateFlow<List<SellerOrder>> = _orders.asStateFlow()
        private val _lowStockThreshold = MutableStateFlow(5)
        override val lowStockThreshold: StateFlow<Int> = _lowStockThreshold.asStateFlow()

        override suspend fun loadSellerWorkspace(sellerId: String, sellerName: String, sellerLocation: String) {}
        override suspend fun getProductForSeller(productId: String, sellerId: String): Product? = null

        override suspend fun createProduct(
            sellerId: String,
            sellerName: String,
            name: String,
            category: String,
            description: String,
            price: Double,
            quantity: Int,
            unit: String,
            imagePaths: List<String>,
            location: String,
            barterAvailable: Boolean,
            barterPreferences: String?,
            listingStatus: ListingStatus,
            barterPreferredCategories: List<String>,
            barterPreferredItems: String?,
            barterPartialCashAllowed: Boolean
        ): Result<Product> {
            val product = SeedDataSource.products.first().copy(
                id = "saved_${savedProducts.size + 1}",
                sellerId = sellerId,
                sellerName = sellerName,
                name = name,
                category = category,
                description = description,
                price = price,
                stock = quantity,
                unit = unit,
                imagePaths = imagePaths,
                sellerLocation = location,
                listingStatus = listingStatus
            )
            savedProducts.add(product)
            _products.value = savedProducts.toList()
            return Result.success(product)
        }

        override suspend fun updateProduct(
            productId: String,
            sellerId: String,
            name: String,
            category: String,
            description: String,
            price: Double,
            quantity: Int,
            unit: String,
            imagePaths: List<String>,
            location: String,
            barterAvailable: Boolean,
            barterPreferences: String?,
            listingStatus: ListingStatus,
            barterPreferredCategories: List<String>,
            barterPreferredItems: String?,
            barterPartialCashAllowed: Boolean
        ) = Result.failure<Product>(UnsupportedOperationException("unused"))

        override suspend fun deleteProduct(productId: String, sellerId: String) = Result.success(Unit)
        override suspend fun toggleAvailability(productId: String, sellerId: String) =
            Result.failure<Product>(UnsupportedOperationException("unused"))
        override suspend fun updateStock(productId: String, sellerId: String, newQuantity: Int) =
            Result.failure<Product>(UnsupportedOperationException("unused"))
        override suspend fun updateOrderStatus(orderId: String, sellerId: String, newStatus: com.villagenova.app.data.model.OrderStatus) =
            Result.success(Unit)
        override suspend fun updateLowStockThreshold(threshold: Int, sellerId: String) {}
    }

    private class FakeAiRepository(
        var failChat: Boolean = false
    ) : AiRepository {
        var lastSignalsSeen: CustomerBrowsingSignals? = null

        override suspend fun generateProductDescription(
            name: String,
            category: String,
            basicDetails: String,
            materialsOrIngredients: String,
            originLocation: String,
            specialCharacteristics: String
        ): Result<GeneratedProductDescription> {
            return Result.success(
                GeneratedProductDescription(
                    attractiveTitle = "$name ($originLocation Craft)",
                    shortDescription = "Made from $materialsOrIngredients in $originLocation.",
                    detailedDescription = "Freshly prepared $name using $materialsOrIngredients.",
                    keyHighlights = listOf("Origin: $originLocation", specialCharacteristics),
                    suggestedTags = listOf("village", "craft"),
                    sellerProvidedFactsUsed = listOf(name, originLocation),
                    aiDisclaimer = "AI-generated suggestion. Verify before publishing."
                )
            )
        }

        override suspend fun chat(
            message: String,
            history: List<AiChatMessage>,
            targetLanguage: String
        ): Result<AiChatResponse> {
            if (failChat) {
                return Result.failure(IllegalStateException("AI service temporarily unreachable."))
            }
            return Result.success(
                AiChatResponse(
                    reply = "Here are matching village products from the database.",
                    matchedProducts = listOf(SeedDataSource.products.first()),
                    suggestedPrompts = listOf("Show barter items"),
                    disclaimer = "Grounded in live marketplace listings."
                )
            )
        }

        override suspend fun translateText(text: String, targetLanguage: String): Result<AiTranslation> =
            Result.success(
                AiTranslation(
                    originalText = text,
                    translatedText = "Translated description",
                    targetLanguage = targetLanguage,
                    disclaimer = "AI-generated translation."
                )
            )

        override suspend fun getRecommendations(
            location: String?,
            signals: CustomerBrowsingSignals
        ): Result<AiRecommendationsResult> {
            lastSignalsSeen = signals
            return Result.success(
                AiRecommendationsResult(
                    sections = listOf(
                        AiRecommendationSection(
                            key = "recommended_for_you",
                            title = "Recommended for You",
                            subtitle = "Tailored picks",
                            products = listOf(SeedDataSource.products[0])
                        ),
                        AiRecommendationSection(
                            key = "recently_viewed",
                            title = "Recently Viewed",
                            subtitle = "Recently explored",
                            products = listOf(SeedDataSource.products[1])
                        )
                    ),
                    personalized = true,
                    fallbackUsed = false
                )
            )
        }

        override suspend fun analyzeProductImage(
            localImagePath: String,
            productName: String,
            category: String
        ): Result<AiImageAssessment> {
            if (localImagePath.startsWith("sample://")) {
                return Result.failure(IllegalArgumentException("Select a gallery photo first."))
            }
            return Result.success(
                AiImageAssessment(
                    summary = "Clear daylight photo of packaged millet.",
                    visibleObservations = listOf("Sealed pouch visible", "Even lighting"),
                    possibleConcerns = emptyList(),
                    imageQualityFeedback = listOf("Sharp focus"),
                    disclaimer = "AI-generated visual observations only. Cannot verify purity."
                )
            )
        }
    }

    @Test
    fun sellerGeneratesEditsAppliesAndSavesAiDescription() = runTest {
        val sellerRepo = FakeSellerRepository()
        val authRepo = FakeSellerAuthRepository()
        val aiRepo = FakeAiRepository()
        val formVm = SellerProductFormViewModel(sellerRepo, authRepo, aiRepo)

        formVm.onNameChange("Heirloom Red Rice")
        formVm.onLocationChange("Kolaripur")
        formVm.onAiMaterialsChange("Unpolished red rice")
        formVm.onAiCharacteristicsChange("Sun-dried")

        formVm.generateDescriptionWithAi()
        advanceUntilIdle()

        val preview = formVm.uiState.value.generatedDescription
        assertNotNull(preview)
        assertTrue(preview!!.attractiveTitle.contains("Kolaripur"))
        // Not automatically applied before seller approval
        assertEquals("Heirloom Red Rice", formVm.uiState.value.name)

        formVm.applyGeneratedDescription()
        assertTrue(formVm.uiState.value.description.contains("Unpolished red rice"))
        // Seller edits generated text before publishing
        formVm.onDescriptionChange(formVm.uiState.value.description + " Packed in 1kg jute bags.")
        formVm.onPriceChange("95")
        formVm.onQuantityChange("12")
        formVm.addSampleImageForCategory()

        formVm.saveProduct(ListingStatus.PUBLISHED)
        advanceUntilIdle()

        assertTrue(formVm.uiState.value.saveCompleted)
        assertEquals(1, sellerRepo.savedProducts.size)
        assertTrue(sellerRepo.savedProducts.first().description.contains("Packed in 1kg jute bags."))
    }

    @Test
    fun sellerRequestsVisualImageAssessmentWithGracefulErrors() = runTest {
        val formVm = SellerProductFormViewModel(
            FakeSellerRepository(),
            FakeSellerAuthRepository(),
            FakeAiRepository()
        )
        formVm.analyzeImageWithAi("sample://GRAINS")
        advanceUntilIdle()
        assertNotNull(formVm.uiState.value.aiImageError)
        assertNull(formVm.uiState.value.imageAssessment)

        formVm.analyzeImageWithAi("/data/local/tmp/sample_photo.jpg")
        advanceUntilIdle()
        assertNull(formVm.uiState.value.aiImageError)
        assertEquals(2, formVm.uiState.value.imageAssessment?.visibleObservations?.size)
        assertTrue(
            formVm.uiState.value.imageAssessment?.disclaimer?.contains("Cannot verify purity") == true
        )
    }

    @Test
    fun aiAssistantHandlesChatMatchesProductsAndSupportsRetry() = runTest {
        val aiRepo = FakeAiRepository(failChat = true)
        val cartRepo = InMemoryCartRepository()
        cartRepo.clearCart()
        val vm = AiAssistantViewModel(aiRepo, cartRepo)

        vm.onInputChange("I need rice under ₹100")
        vm.sendMessage()
        advanceUntilIdle()

        assertEquals("I need rice under ₹100", vm.uiState.value.lastFailedPrompt)
        assertTrue(vm.uiState.value.messages.last().isError)

        // Retry after backend recovers
        aiRepo.failChat = false
        vm.retryLastPrompt()
        advanceUntilIdle()

        val lastMsg = vm.uiState.value.messages.last()
        assertFalse(lastMsg.isError)
        assertEquals(ChatSender.ASSISTANT, lastMsg.sender)
        assertEquals(1, lastMsg.matchedProducts.size)

        vm.addProductToCart(lastMsg.matchedProducts.first())
        assertEquals(1, cartRepo.cartItems.value.size)
    }

    @Test
    fun homeViewModelLoadsRecommendationsUsingCustomerBrowsingSignals() = runTest {
        val tracker = InMemoryCustomerActivityTracker()
        tracker.recordProductView("prod_2", "Fresh Produce")
        tracker.recordSearchQuery("millet")

        val aiRepo = FakeAiRepository()
        val homeVm = HomeViewModel(
            marketplaceRepository = DefaultMarketplaceRepository(StubRemoteDataSource()),
            cartRepository = InMemoryCartRepository(),
            aiRepository = aiRepo,
            customerActivityTracker = tracker
        )
        advanceUntilIdle()

        assertEquals(listOf("prod_2"), aiRepo.lastSignalsSeen?.recentProductIds)
        assertEquals(listOf("millet"), aiRepo.lastSignalsSeen?.recentSearchQueries)
        assertEquals(2, homeVm.uiState.value.recommendationSections.size)
        assertTrue(VillageNovaRoute.AiAssistant.route in VillageNovaRoute.protectedRoutes)
        assertTrue(VillageNovaRoute.AiAssistant.route !in VillageNovaRoute.sellerOnlyRoutes)
    }
}
