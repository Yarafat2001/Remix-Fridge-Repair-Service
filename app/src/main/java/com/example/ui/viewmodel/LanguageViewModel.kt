package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AppPreferencesRepository
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LanguageViewModel(
  private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {

  val language: StateFlow<AppLanguage> =
    preferencesRepository.languageFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = AppLanguage.BN,
    )

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch {
      preferencesRepository.setLanguage(language)
    }
  }

  fun toggleLanguage() {
    val next = if (language.value == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
    setLanguage(next)
  }
}
