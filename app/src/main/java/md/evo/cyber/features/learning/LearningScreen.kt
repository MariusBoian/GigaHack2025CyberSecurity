package md.evo.cyber.features.learning

import android.content.ActivityNotFoundException
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/* ------------ Data model ------------ */

private data class Question(
    val text: String,
    val answers: List<String>,
    val correctIndex: Int,
    val explanationIfWrong: String,
    val resourceTitle: String,
    val resourceUrl: String
)

private fun securityQuiz(): List<Question> = listOf(
    Question(
        text = "Care este cel mai puternic semn că un link este malițios?",
        answers = listOf(
            "Are certificat HTTPS și lacăt în bară",
            "Domeniul este scris greșit (ex. faceb00k.com / rnicrosoft.com)",
            "Pagina are logo-ul corect"
        ),
        correctIndex = 1,
        explanationIfWrong = "Atacatorii imită brandul, dar nu pot copia domeniul exact. Fii atent la litere schimbate sau domenii ciudate.",
        resourceTitle = "DNSC – Recomandări anti-phishing",
        resourceUrl = "https://www.dnsc.ro/"
    ),
    Question(
        text = "Ce metodă de autentificare în doi pași (2FA) este cea mai sigură pentru utilizatorul obișnuit?",
        answers = listOf(
            "Cod prin SMS",
            "Aplicație de autentificare (Google/Microsoft Authenticator)",
            "Întrebare de securitate"
        ),
        correctIndex = 1,
        explanationIfWrong = "SMS-ul poate fi interceptat/portat. Aplicațiile de autentificare sau cheile hardware sunt preferabile.",
        resourceTitle = "Google Safety Center – Securitatea contului",
        resourceUrl = "https://safety.google/intl/ro/"
    ),
    Question(
        text = "Ești pe Wi-Fi public. Ce trebuie EVITAT?",
        answers = listOf(
            "Autentificarea în contul bancar sau transmiterea datelor cardului",
            "Citirea știrilor",
            "Vizionarea de conținut video"
        ),
        correctIndex = 0,
        explanationIfWrong = "Pe rețele publice atacatorii pot intercepta traficul. Evită operațiuni sensibile sau folosește VPN.",
        resourceTitle = "Sfaturi securitate pe Internet (RO)",
        resourceUrl = "https://safety.google/intl/ro/"
    ),
    Question(
        text = "Cea mai bună practică pentru parole este:",
        answers = listOf(
            "O parolă scurtă reutilizată peste tot",
            "Parole lungi și unice + manager de parole",
            "Parole distribuite prietenilor pentru back-up"
        ),
        correctIndex = 1,
        explanationIfWrong = "Parolele unice, lungi, gestionate cu un manager reduc drastic compromiterea în lanț.",
        resourceTitle = "Ghid parole & manager de parole",
        resourceUrl = "https://safety.google/intl/ro/"
    ),
    Question(
        text = "Primești un .docx care cere „Enable macros/Enable content”. Ce faci?",
        answers = listOf(
            "Activez macro-urile ca să văd documentul",
            "Nu activez; macro-urile pot instala malware",
            "Ignor și trimit mai departe colegilor"
        ),
        correctIndex = 1,
        explanationIfWrong = "Macro-urile pot rula cod malițios. Nu le activa decât dacă ești 100% sigur de sursă.",
        resourceTitle = "Microsoft – Macrocomenzi și riscuri (RO)",
        resourceUrl = "https://support.microsoft.com/ro-ro/office/activarea-sau-dezactivarea-macrocomenzilor-7d6b4f4d-e042-4bcb-b980-5aa0bafc65f5"
    ),
    Question(
        text = "Un cod QR te duce spre o pagină de logare. Ce e corect?",
        answers = listOf(
            "Introduc imediat datele",
            "Verific URL-ul real și mă loghez doar pe domeniul oficial",
            "Fac poză la codul QR și o trimit prietenilor"
        ),
        correctIndex = 1,
        explanationIfWrong = "Codurile QR pot ascunde linkuri malițioase. Verifică domeniul înainte de autentificare.",
        resourceTitle = "DNSC – Alerte & recomandări",
        resourceUrl = "https://www.dnsc.ro/"
    ),
    Question(
        text = "Cum e cel mai bine să gestionezi actualizările de sistem/aplicații?",
        answers = listOf(
            "Amân cât pot",
            "Activez actualizările automate",
            "Actualizez doar dacă primesc link pe email"
        ),
        correctIndex = 1,
        explanationIfWrong = "Patch-urile închid breșe folosite de atacatori. Actualizările automate sunt esențiale.",
        resourceTitle = "Secure Our World – bune practici",
        resourceUrl = "https://www.cisa.gov/secure-our-world"
    ),
    Question(
        text = "Care afirmație despre backup e corectă?",
        answers = listOf(
            "E destul un singur backup pe același laptop",
            "Regula 3-2-1: 3 copii, pe 2 medii, 1 off-site",
            "Backup o dată pe an"
        ),
        correctIndex = 1,
        explanationIfWrong = "Regula 3-2-1 crește reziliența la ransomware/defecțiuni.",
        resourceTitle = "Regula de backup 3-2-1 (RO)",
        resourceUrl = "https://www.acronis.com/ro-ro/blog/posts/what-is-321-backup-rule/"
    ),
    Question(
        text = "O aplicație de lanternă cere acces la contacte și SMS. Ce faci?",
        answers = listOf(
            "Acord toate permisiunile",
            "Refuz permisiuni inutile și caut aplicație de încredere",
            "Instalez din magazin neoficial"
        ),
        correctIndex = 1,
        explanationIfWrong = "Permisiunile inutile pot expune date. Instalează aplicații reputabile, cu permisiuni minime.",
        resourceTitle = "Sfaturi siguranță pe mobil",
        resourceUrl = "https://safety.google/intl/ro/"
    ),
    Question(
        text = "Primești un apel „urgent” care cere codul 2FA. Cum reacționezi?",
        answers = listOf(
            "Ofer codul; e de la suport",
            "Nu divulg niciodată coduri/parole; închid și verific independent",
            "Trimit poză cu ecusonul pe WhatsApp"
        ),
        correctIndex = 1,
        explanationIfWrong = "Niciun suport legitim nu cere coduri de autentificare. Verifică pe canalul oficial.",
        resourceTitle = "DNSC – Inginerie socială",
        resourceUrl = "https://www.dnsc.ro/"
    )
)

/* ------------ UI ------------ */

@Composable
fun LearningScreen() {
    val questions = remember { securityQuiz() }
    val uri = LocalUriHandler.current

    // Keep it simple & crash-safe
    val selected = remember { mutableStateListOf<Int?>().apply { repeat(questions.size) { add(null) } } }
    var index by remember { mutableStateOf(0) }
    var submitted by remember { mutableStateOf(false) }

    if (submitted) {
        // ---------- Review (no hints given before this) ----------
        val correct = selected.indices.count { i -> selected[i] == questions[i].correctIndex }
        val score = ((correct * 100f) / questions.size.coerceAtLeast(1)).coerceIn(0f, 100f)
        val mistakes = questions.indices.filter { i -> selected[i] != questions[i].correctIndex }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Rezultat", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = score / 100f, modifier = Modifier.fillMaxWidth())
            Text("Ai obținut ${score.toInt()}/100 puncte (${correct} corecte din ${questions.size}).")

            // Show every question with all options; color according to context
            questions.forEachIndexed { i, q ->
                ElevatedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(q.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        q.answers.forEachIndexed { aIdx, ans ->
                            val isCorrect = aIdx == q.correctIndex
                            val isChosen  = selected[i] == aIdx
                            val wrongChoice = isChosen && !isCorrect

                            val fg = when {
                                isCorrect   -> Color(0xFF2ECC71)          // green
                                wrongChoice -> Color(0xFFE74C3C)          // red
                                else        -> MaterialTheme.colorScheme.onSurface
                            }
                            val bg = when {
                                isCorrect   -> Color(0x262ECC71)          // green tint (alpha 0x26)
                                wrongChoice -> Color(0x26E74C3C)          // red tint
                                else        -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val icon = when {
                                isCorrect   -> Icons.Filled.CheckCircle
                                wrongChoice -> Icons.Filled.Cancel
                                else        -> null
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(bg)                 // ⬅️ replaces Surface, prevents the tall block
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                if (icon != null) {
                                    Icon(icon, contentDescription = null, tint = fg)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = ans,
                                    color = fg,
                                    modifier = Modifier.weight(1f) // keeps chip from pushing height weirdly
                                )
                                if (isChosen) {
                                    Spacer(Modifier.width(8.dp))
                                    AssistChip(onClick = {}, label = {
                                        Text(if (isCorrect) "corect ✔" else "alegerea ta")
                                    })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        // If answered wrong, show explanation and resource
                        if (selected[i] != q.correctIndex) {
                            Text("Explicație: ${q.explanationIfWrong}")
                            TextButton(onClick = {
                                try { uri.openUri(q.resourceUrl) } catch (_: ActivityNotFoundException) {}
                            }) { Text("Resursă: ${q.resourceTitle}") }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { submitted = false; index = 0 }) { Text("Revizuiește") }
                Button(onClick = {
                    for (i in selected.indices) selected[i] = null
                    index = 0; submitted = false
                }) { Text("Refă testul") }
            }
        }
        return
    }

    // ---------- Quiz flow (no correctness hints here) ----------
    val q = questions[index]
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Micro-learning: Securitate online", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        val progress = ((index + 1f) / questions.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
        Text("Întrebarea ${index + 1} din ${questions.size}")

        ElevatedCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(q.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                q.answers.forEachIndexed { i, ans ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        RadioButton(
                            selected = selected[index] == i,
                            onClick = { selected[index] = i }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(ans)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(enabled = index > 0, onClick = { index-- }) { Text("Înapoi") }

            if (index < questions.lastIndex) {
                Button(enabled = selected[index] != null, onClick = { index++ }) { Text("Următoarea") }
            } else {
                Button(
                    enabled = selected.none { it == null },
                    onClick = { submitted = true }
                ) { Text("Finalizează testul") }
            }
        }
    }
}
