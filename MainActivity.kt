package com.ventrofashions.app

import android.os.Bundle
import java.util.Locale
import com.ventrofashions.app.auth.AuthRepository
import com.ventrofashions.app.data.OfflineStore
import com.ventrofashions.app.data.ProductEntity
import com.ventrofashions.app.network.VentroApiFactory
import com.ventrofashions.app.sync.SyncScheduler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF111111)
private val Gold = Color(0xFFC6A66B)
private val Cream = Color(0xFFF4F0E8)
private val Muted = Color(0xFF827B70)

private fun deviceCountry(): String = when (Locale.getDefault().country.uppercase(Locale.ROOT)) {
    "ZW" -> "Zimbabwe"
    "ZA" -> "South Africa"
    "BW" -> "Botswana"
    "ZM" -> "Zambia"
    "GB" -> "United Kingdom"
    "US" -> "United States"
    else -> "Other"
}

private fun currencyForCountry(country: String): String = when (country) {
    "Zimbabwe" -> "USD"
    "South Africa" -> "ZAR"
    "Botswana" -> "BWP"
    "Zambia" -> "ZMW"
    "United Kingdom" -> "GBP"
    "United States" -> "USD"
    else -> "USD"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SyncScheduler.scheduleCatalogueRefresh(this)
        setContent { VentroApp() }
    }
}

@Composable
fun VentroApp() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("ventro_preferences", android.content.Context.MODE_PRIVATE)
    }
    val initialCountry = remember { preferences.getString("country", null) ?: deviceCountry() }
    var page by remember { mutableStateOf("Home") }
    var country by remember { mutableStateOf(initialCountry) }
    var currency by remember {
        mutableStateOf(preferences.getString("currency", null) ?: currencyForCountry(initialCountry))
    }
    LaunchedEffect(country, currency) {
        preferences.edit().putString("country", country).putString("currency", currency).apply()
    }
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Ink, secondary = Gold, background = Cream, surface = Color.White
    )) {
        Scaffold(
            containerColor = Cream,
            bottomBar = {
                NavigationBar(containerColor = Ink, contentColor = Color.White) {
                    listOf("Home", "Shop", "Cart", "Account").forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = {
                                Icon(
                                    when(item) {
                                        "Home" -> Icons.Default.Home
                                        "Shop" -> Icons.Default.ShoppingBag
                                        "Cart" -> Icons.Default.ShoppingCart
                                        else -> Icons.Default.Person
                                    }, contentDescription = item
                                )
                            },
                            label = { Text(item) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Gold, selectedTextColor = Gold,
                                indicatorColor = Color(0xFF30291E),
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            )
                        )
                    }
                }
            }
        ) { padding ->
            when(page) {
                "Home" -> StoreHome(Modifier.padding(padding), onShop = { page = "Shop" })
                "Shop" -> ShopPage(Modifier.padding(padding), country, currency,
                    onCountry = { country = it }, onCurrency = { currency = it })
                "Cart" -> SimplePage(Modifier.padding(padding), "Your Cart",
                    "Your basket will be stored on this device and synchronised when online.")
                else -> AccountPage(Modifier.padding(padding))
            }
        }
    }
}

@Composable
fun BrandHeader() {
    Column(Modifier.fillMaxWidth().background(Ink).padding(20.dp)) {
        Text("VENTRO V", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("F A S H I O N S", color = Color.White, fontSize = 11.sp, letterSpacing = 3.sp)
    }
}

@Composable
fun StoreHome(modifier: Modifier = Modifier, onShop: () -> Unit) {
    Column(modifier.fillMaxSize().background(Cream)) {
        BrandHeader()
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("STYLE THAT SPEAKS.", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Discover fashion, footwear and accessories.", color = Muted)
            Box(Modifier.fillMaxWidth().height(170.dp).background(Ink, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("THE NEW COLLECTION", color = Gold, fontWeight = FontWeight.Bold)
                    Text("COMING INTO FOCUS", color = Color.White, fontSize = 20.sp)
                }
            }
            Text("Shop by category", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Women", "Men", "Shoes", "Accessories").forEach {
                    Surface(color = Color.White, shape = RoundedCornerShape(12.dp)) {
                        Text(it, Modifier.padding(horizontal = 12.dp, vertical = 12.dp), color = Ink)
                    }
                }
            }
            Button(onClick = onShop, colors = ButtonDefaults.buttonColors(containerColor = Ink),
                modifier = Modifier.fillMaxWidth()) { Text("EXPLORE SHOP", color = Gold) }
        }
    }
}

@Composable
fun ShopPage(modifier: Modifier, country: String, currency: String,
             onCountry: (String) -> Unit, onCurrency: (String) -> Unit) {
    val context = LocalContext.current
    val offlineStore = remember { OfflineStore(context) }
    val products by offlineStore.products().collectAsState(initial = emptyList())
    var syncMessage by remember { mutableStateOf("Loading saved catalogue…") }
    var syncing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        syncing = true
        try {
            val response = VentroApiFactory.create().getProducts()
            response.products.forEach { item ->
                offlineStore.saveSyncedProduct(
                    ProductEntity(
                        id = item.id,
                        name = item.name,
                        productCode = item.productCode,
                        category = item.category,
                        description = item.description,
                        priceUsdCents = item.priceUsdMinor,
                        priceZiGMinor = item.priceZigMinor,
                        priceZarMinor = item.priceZarMinor,
                        priceBwpMinor = item.priceBwpMinor,
                        priceZmwMinor = item.priceZmwMinor,
                        priceGbpMinor = item.priceGbpMinor,
                        stockQuantity = item.stockQuantity,
                        updatedAt = item.updatedAt,
                        needsSync = false
                    )
                )
            }
            syncMessage = if (response.products.isEmpty()) {
                "The online catalogue is empty. Products added by the store will appear here."
            } else {
                "Catalogue updated. Products are saved on this device for offline viewing."
            }
        } catch (_: Exception) {
            syncMessage = "Could not reach the store. Any previously saved products remain available offline."

        } finally {
            syncing = false
        }
    }

    fun formatPrice(product: ProductEntity): String {
        val minor = when (currency) {
            "USD" -> product.priceUsdCents
            "ZiG" -> product.priceZiGMinor
            "ZAR" -> product.priceZarMinor
            "BWP" -> product.priceBwpMinor
            "ZMW" -> product.priceZmwMinor
            "GBP" -> product.priceGbpMinor
            else -> null
        }
        return if (minor == null) "Price not set" else "$currency ${"%.2f".format(minor / 100.0)}"
    }

    Column(modifier.fillMaxSize().background(Cream)) {
        BrandHeader()
        LazyColumn(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Shop catalogue", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Ink)
            }
            item {
                Text("Country / region", color = Muted)
                var expanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text(country) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        listOf("Zimbabwe", "South Africa", "Botswana", "Zambia", "United Kingdom", "United States", "Other").forEach {
                            DropdownMenuItem(text = { Text(it) }, onClick = {
                                onCountry(it); expanded = false
                                when (it) {
                                    "Zimbabwe" -> onCurrency("USD")
                                    "South Africa" -> onCurrency("ZAR")
                                    "Botswana" -> onCurrency("BWP")
                                    "Zambia" -> onCurrency("ZMW")
                                    "United Kingdom" -> onCurrency("GBP")
                                    "United States" -> onCurrency("USD")
                                }
                            })
                        }
                    }
                }
            }
            item {
                Text("Display currency", color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("USD", "ZiG", "ZAR", "BWP", "ZMW", "GBP").forEach {
                        FilterChip(selected = currency == it, onClick = { onCurrency(it) }, label = { Text(it) })
                    }
                }
                Text("Only currencies with a configured product price are shown as prices. No exchange rate is guessed.",
                    color = Muted, fontSize = 11.sp)
            }
            item {
                Text(syncMessage, color = Muted, fontSize = 12.sp)
            }
            if (products.isEmpty()) {
                item {
                    Surface(color = Color.White, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text(if (syncing) "Connecting to store…" else "No products available",
                                color = Ink, fontWeight = FontWeight.Bold)
                            Text("The catalogue will remain available offline after its first successful sync.",
                                color = Muted)
                        }
                    }
                }
            } else {
                items(products.size) { index ->
                    val product = products[index]
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(product.name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(product.category, color = Muted, fontSize = 12.sp)
                            if (product.description.isNotBlank()) Text(product.description, color = Muted)
                            Text(formatPrice(product), color = Ink, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (product.stockQuantity > 0) "In stock: ${product.stockQuantity}" else "Currently unavailable",
                                color = Muted, fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            item {
                Text("Country selection sets a suggested currency. You can change it at any time. Product prices must be configured by the store administrator for each currency.",
                    color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun SimplePage(modifier: Modifier, title: String, description: String) {
    Column(modifier.fillMaxSize().background(Cream)) {
        BrandHeader()
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 26.sp, color = Ink, fontWeight = FontWeight.Bold)
            Text(description, color = Muted)
        }
    }
}


@Composable
fun AccountPage(modifier: Modifier = Modifier) {
    var isRegister by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Sign in to access your account.") }
    var busy by remember { mutableStateOf(false) }
    var signedInRole by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authRepository = remember { AuthRepository(context) }

    Column(modifier.fillMaxSize().background(Cream)) {
        BrandHeader()
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(if (isRegister) "Create account" else "Welcome back",
                fontSize = 26.sp, color = Ink, fontWeight = FontWeight.Bold)
            Text("One secure sign-in. Your account permissions determine what you can access.",
                color = Muted)
            if (isRegister) {
                OutlinedTextField(
                    value = displayName, onValueChange = { displayName = it },
                    label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            OutlinedTextField(
                value = email, onValueChange = { email = it },
                label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it },
                label = { Text("Password") }, modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                )
            )
            signedInRole?.let { role ->
                Surface(color = Color(0xFFE9E0D0), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Signed in successfully", color = Ink, fontWeight = FontWeight.Bold)
                        Text("Account access: $role", color = Muted)
                        TextButton(onClick = {
                            authRepository.signOut()
                            signedInRole = null
                            message = "You have signed out."
                        }) { Text("SIGN OUT", color = Ink) }
                    }
                }
            }
            Text(message, color = Muted, fontSize = 13.sp)
            Button(
                onClick = {
                    scope.launch {
                        busy = true
                        message = "Connecting securely..."
                        try {
                            val role = if (isRegister) {
                                authRepository.register(displayName, email, password)
                            } else {
                                authRepository.signIn(email, password)
                            }
                            signedInRole = role
                            message = "Your account has been authenticated."
                        } catch (error: Exception) {
                            message = when {
                                error.message?.contains("Unable to resolve host", true) == true ->
                                    "Cannot reach the account service. Check your internet connection and backend URL."
                                error.message?.contains("401") == true ->
                                    "Email or password is incorrect."
                                error.message?.contains("409") == true ->
                                    "An account with this email already exists."
                                else -> "Account service unavailable. The backend must be deployed and configured first."
                            }
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && email.isNotBlank() && password.isNotBlank() &&
                    (!isRegister || displayName.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Ink)
            ) {
                Text(
                    when {
                        busy -> "PLEASE WAIT..."
                        isRegister -> "CREATE ACCOUNT"
                        else -> "SIGN IN"
                    },
                    color = Gold
                )
            }
            TextButton(onClick = {
                isRegister = !isRegister
                message = if (isRegister) "Create your customer account." else "Sign in to your account."
            }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (isRegister) "Already have an account? Sign in"
                    else "New to Ventro? Create an account",
                    color = Ink
                )
            }
            Text(
                "Staff and administrator access is assigned by the business. Public registration cannot select these roles.",
                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center
            )
        }
    }
}
