package md.evo.cyber.features.verify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import md.evo.cyber.core.reputation.MultiSourceScanner
import md.evo.cyber.core.reputation.ScanBundle
import java.io.File

data class VerifyUiState(
    val isLoading: Boolean = false,
    val includeDetails: Boolean = false,
    val data: ScanBundle? = null,
    val error: String? = null
)

class VerifyViewModel : ViewModel() {

    private val _state = MutableStateFlow(VerifyUiState())
    val state = _state.asStateFlow()

    fun setIncludeDetails(on: Boolean) {
        _state.value = _state.value.copy(includeDetails = on)
    }

    /** URL -> GSB + urlscan.io + VirusTotal (+ Any.run stub) */
    fun scanUrl(url: String) = runJob {
        MultiSourceScanner.scanUrlAll(url, _state.value.includeDetails)
    }

    /** Hash (SHA-256) -> VirusTotal (+ Any.run stub) */
    fun scanHash(hash: String) = runJob {
        MultiSourceScanner.scanHashAll(hash, _state.value.includeDetails)
    }

    /** File upload (where supported) + hash fallback -> VirusTotal (+ Any.run stub) */
    fun scanFile(file: File, mime: String) = runJob {
        MultiSourceScanner.uploadAndScanAll(file, mime, _state.value.includeDetails)
    }

    private fun runJob(block: suspend () -> ScanBundle) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null, data = null)
            try {
                val result = withContext(Dispatchers.IO) { block() }
                _state.value = _state.value.copy(isLoading = false, data = result)
            } catch (t: Throwable) {
                _state.value = _state.value.copy(isLoading = false, error = t.message ?: "Eroare")
            }
        }
    }
}
