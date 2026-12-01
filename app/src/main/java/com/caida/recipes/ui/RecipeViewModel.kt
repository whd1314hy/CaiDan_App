package com.caida.recipes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.caida.recipes.RecipeApp
import com.caida.recipes.data.local.RecipeEntity
import com.caida.recipes.data.mqtt.MqttManager
import com.caida.recipes.data.repository.RecipeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeViewModel(
    private val repository: RecipeRepository,
    private val mqtt: MqttManager
) : ViewModel() {

    // null = 全部类别
    private val category = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")

    val recipes: StateFlow<List<RecipeEntity>> =
        combine(category, query) { c, q -> c to q }
            .flatMapLatest { (c, q) ->
                when {
                    q.isNotBlank() -> repository.search(q.trim())
                    c != null -> repository.observeByCategory(c)
                    else -> repository.observeAll()
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val connected: StateFlow<Boolean> = mqtt.connected
    val lastError: StateFlow<String?> = mqtt.lastError
    val selectedCategory: StateFlow<String?> = category.asStateFlow()

    fun setCategory(c: String?) {
        category.value = c
    }

    fun setQuery(q: String) {
        query.value = q
    }

    fun save(recipe: RecipeEntity) = viewModelScope.launch { repository.save(recipe) }
    fun delete(id: String) = viewModelScope.launch { repository.delete(id) }
    fun reconnect() = mqtt.reconnect()
    fun changeGroup(group: String) = mqtt.changeGroup(group)
}

class RecipeViewModelFactory(private val app: RecipeApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        RecipeViewModel(app.repository, app.mqttManager) as T
}
