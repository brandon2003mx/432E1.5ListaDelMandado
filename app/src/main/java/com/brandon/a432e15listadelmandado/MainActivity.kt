package com.brandon.a432e15listadelmandado

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.brandon.a432e15listadelmandado.ui.theme._432E15ListaDelMandadoTheme
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.*

// --- CONFIGURACIÓN DATASTORE ---
val Context.dataStore by preferencesDataStore(name = "shopping_prefs")

// --- MODELOS ---
data class Product(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String,
    var isChecked: Boolean = false
)

data class ShoppingList(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<Product> = emptyList()
)

// --- VIEWMODEL CON PERSISTENCIA ---
class ShoppingListViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = application.dataStore
    private val gson = Gson()
    
    private val LISTS_KEY = stringPreferencesKey("shopping_lists")
    private val CUSTOM_PRODUCTS_KEY = stringPreferencesKey("custom_products")

    var shoppingLists by mutableStateOf(listOf<ShoppingList>())
    var customProducts = mutableStateListOf<Product>()
    
    val categories = listOf("Abarrotes", "Limpieza", "Frutas", "Carnes", "Lácteos")
    val defaultProducts = listOf(
        Product(name = "Arroz", category = "Abarrotes"),
        Product(name = "Frijol", category = "Abarrotes"),
        Product(name = "Jabón", category = "Limpieza"),
        Product(name = "Cloro", category = "Limpieza"),
        Product(name = "Manzana", category = "Frutas"),
        Product(name = "Plátano", category = "Frutas"),
        Product(name = "Pollo", category = "Carnes"),
        Product(name = "Leche", category = "Lácteos")
    )

    var currentEditingListId by mutableStateOf<String?>(null)
    var selectedProducts = mutableStateListOf<Product>()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            val listsJson = dataStore.data.map { it[LISTS_KEY] }.first()
            if (!listsJson.isNullOrEmpty()) {
                val type = object : TypeToken<List<ShoppingList>>() {}.type
                shoppingLists = gson.fromJson(listsJson, type)
            }

            val productsJson = dataStore.data.map { it[CUSTOM_PRODUCTS_KEY] }.first()
            if (!productsJson.isNullOrEmpty()) {
                val type = object : TypeToken<List<Product>>() {}.type
                val loadedProducts: List<Product> = gson.fromJson(productsJson, type)
                customProducts.clear()
                customProducts.addAll(loadedProducts)
            }
        }
    }

    private fun saveData() {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[LISTS_KEY] = gson.toJson(shoppingLists)
                prefs[CUSTOM_PRODUCTS_KEY] = gson.toJson(customProducts.toList())
            }
        }
    }

    fun createList(name: String) {
        val newList = ShoppingList(name = name)
        shoppingLists = shoppingLists + newList
        currentEditingListId = newList.id
        selectedProducts.clear()
        saveData()
    }

    fun deleteList(list: ShoppingList) {
        shoppingLists = shoppingLists.filter { it.id != list.id }
        saveData()
    }

    fun saveSelectedProducts() {
        currentEditingListId?.let { id ->
            shoppingLists = shoppingLists.map {
                if (it.id == id) it.copy(items = selectedProducts.toList()) else it
            }
        }
        saveData()
    }

    fun toggleProductCheck(listId: String, productId: String) {
        shoppingLists = shoppingLists.map { list ->
            if (list.id == listId) {
                list.copy(items = list.items.map { 
                    if (it.id == productId) it.copy(isChecked = !it.isChecked) else it 
                })
            } else list
        }
        saveData()
    }
    
    fun deleteProductFromList(listId: String, productId: String) {
        shoppingLists = shoppingLists.map { list ->
            if (list.id == listId) {
                list.copy(items = list.items.filter { it.id != productId })
            } else list
        }
        saveData()
    }

    fun addCustomProduct(name: String, category: String) {
        val newProduct = Product(name = name, category = category)
        customProducts.add(newProduct)
        selectedProducts.add(newProduct)
        saveData()
    }
}

// --- PANTALLAS ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: ShoppingListViewModel, onNavigateToCreate: () -> Unit, onNavigateToList: (String) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    var listName by remember { mutableStateOf("") }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Mis Listas") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Crear Lista")
            }
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            items(viewModel.shoppingLists) { list ->
                ListItem(
                    headlineContent = { Text(list.name) },
                    trailingContent = {
                        IconButton(onClick = { viewModel.deleteList(list) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    modifier = Modifier.clickable { onNavigateToList(list.id) }
                )
            }
        }

        if (showDialog) {
            AlertDialog(
                onDismissRequest = { showDialog = false },
                title = { Text("Nueva Lista") },
                text = { TextField(value = listName, onValueChange = { listName = it }, label = { Text("Nombre de la lista") }) },
                confirmButton = {
                    Button(onClick = {
                        if (listName.isNotBlank()) {
                            viewModel.createList(listName)
                            showDialog = false
                            listName = ""
                            onNavigateToCreate()
                        }
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancelar") } }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectProductsScreen(viewModel: ShoppingListViewModel, onBack: () -> Unit, onFinish: () -> Unit) {
    var selectedCategory by remember { mutableStateOf(viewModel.categories.first()) }
    var customProductName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Seleccionar Productos") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextField(
                        value = customProductName,
                        onValueChange = { customProductName = it },
                        placeholder = { Text("Nuevo producto...") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (customProductName.isNotBlank()) {
                            viewModel.addCustomProduct(customProductName, selectedCategory)
                            customProductName = ""
                        }
                    }) { Icon(Icons.Default.Add, contentDescription = "Agregar") }
                    Button(onClick = {
                        viewModel.saveSelectedProducts()
                        onFinish()
                    }) { Text("Filtrar / Crear") }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            LazyRow(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                items(viewModel.categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                val allAvailableProducts = viewModel.defaultProducts + viewModel.customProducts
                val productsToShow = allAvailableProducts.filter { it.category == selectedCategory }
                
                items(productsToShow) { product ->
                    val isSelected = viewModel.selectedProducts.any { it.name == product.name }
                    ListItem(
                        headlineContent = { Text(product.name) },
                        trailingContent = {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) viewModel.selectedProducts.add(product)
                                    else viewModel.selectedProducts.removeAll { it.name == product.name }
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(listId: String, viewModel: ShoppingListViewModel, onBack: () -> Unit, onAddMore: () -> Unit) {
    val list = viewModel.shoppingLists.find { it.id == listId } ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(list.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.Home, contentDescription = "Inicio") }
                },
                actions = {
                    IconButton(onClick = onAddMore) { Icon(Icons.Default.AddCircle, contentDescription = "Agregar más") }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            items(list.items) { product ->
                ListItem(
                    headlineContent = {
                        Text(
                            text = product.name,
                            textDecoration = if (product.isChecked) TextDecoration.LineThrough else null,
                            color = if (product.isChecked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingContent = {
                        Checkbox(checked = product.isChecked, onCheckedChange = { viewModel.toggleProductCheck(listId, product.id) })
                    },
                    trailingContent = {
                        IconButton(onClick = { viewModel.deleteProductFromList(listId, product.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Borrar", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ShoppingApp() {
    val navController = rememberNavController()
    val viewModel: ShoppingListViewModel = viewModel()

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            MainScreen(
                viewModel = viewModel,
                onNavigateToCreate = { navController.navigate("select_products") },
                onNavigateToList = { id -> navController.navigate("list_detail/$id") }
            )
        }
        composable("select_products") {
            SelectProductsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onFinish = {
                    viewModel.currentEditingListId?.let { id ->
                        navController.navigate("list_detail/$id") {
                            popUpTo("main")
                        }
                    }
                }
            )
        }
        composable(
            "list_detail/{listId}",
            arguments = listOf(navArgument("listId") { type = NavType.StringType })
        ) { backStackEntry ->
            val listId = backStackEntry.arguments?.getString("listId") ?: ""
            ListDetailScreen(
                listId = listId,
                viewModel = viewModel,
                onBack = { navController.navigate("main") { popUpTo("main") { inclusive = true } } },
                onAddMore = {
                    viewModel.currentEditingListId = listId
                    viewModel.selectedProducts.clear()
                    val currentList = viewModel.shoppingLists.find { it.id == listId }
                    currentList?.items?.let { viewModel.selectedProducts.addAll(it) }
                    navController.navigate("select_products")
                }
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            _432E15ListaDelMandadoTheme {
                ShoppingApp()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    _432E15ListaDelMandadoTheme {
        val context = LocalContext.current
        MainScreen(ShoppingListViewModel(context.applicationContext as Application), {}, {})
    }
}
