package md.evo.cyber.core.model

data class IncidentReport(
    val name: String,
    val email: String,
    val description: String,
    val attachments: List<String> // file paths or content URIs as strings
)
