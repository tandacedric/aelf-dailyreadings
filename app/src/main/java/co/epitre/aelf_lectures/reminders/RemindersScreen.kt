package co.epitre.aelf_lectures.reminders

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.pray.Hour
import co.epitre.aelf_lectures.pray.icon
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.ChoicePill
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.ListRow
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.SectionTitle
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.TimeWheel
import co.epitre.aelf_lectures.ui.Toggle
import java.util.Calendar

@Composable
fun RemindersScreen(activity: LecturesActivity) {
    val colors = Aelf.colors
    val context = LocalContext.current
    var edited by remember { mutableStateOf<Reminder?>(null) }
    var canNotify by remember { mutableStateOf(Reminders.canNotify(context)) }
    var canBeExact by remember { mutableStateOf(Reminders.canBeExact(context)) }
    var canBubble by remember { mutableStateOf(GospelBubble.isAllowed(context)) }

    // The permissions are granted from the settings of the phone
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canNotify = Reminders.canNotify(context)
        canBubble = GospelBubble.isAllowed(context)
        val wasExact = canBeExact
        canBeExact = Reminders.canBeExact(context)
        if (canBeExact && !wasExact) {
            Reminders.scheduleAll(context)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        canNotify = isGranted
    }

    fun save(reminder: Reminder) {
        Reminders.save(context, reminder)
        if (!reminder.isEnabled) {
            return
        }
        if (!Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            activity.shell.show("C’est noté : ${reminder.kind.title.replaceFirstChar { it.lowercase() }}, ${reminder.timeLabel}")
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        RoundIconButton(
            Huge.Back, "Retour",
            { activity.onBackPressedDispatcher.onBackPressed() },
            Modifier.padding(start = 10.dp, top = 6.dp)
        )
        Column(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 620.dp)
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Mes rappels", style = AelfType.screenTitle, color = colors.ink)
                Text(
                    "Un petit signe au bon moment, avec le titre du jour.",
                    style = AelfType.body, color = colors.inkSoft
                )
            }

            if ((Reminders.list.any { it.isEnabled } || GospelQuestion.isEnabled) && !canNotify) {
                Notice(
                    "Les notifications sont désactivées",
                    "Sans elles, tes rappels restent muets.",
                    "Les activer"
                ) { openNotificationSettings(context) }
            } else if (Reminders.list.any { it.isEnabled } && !canBeExact) {
                Notice(
                    "Tes rappels peuvent arriver en retard",
                    "Pour économiser la batterie, ton téléphone peut les décaler. Autorise les alarmes pour les recevoir à l’heure.",
                    "Autoriser"
                ) { openAlarmSettings(context) }
            }

            Reminders.list.forEach { reminder ->
                key(reminder.id) {
                    ReminderCard(reminder, onEdit = { edited = reminder }, onToggle = { save(reminder.copy(isEnabled = it)) })
                }
            }

            QuestionRow(onToggle = { isEnabled ->
                GospelQuestion.enable(context, isEnabled)
                if (isEnabled && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            })

            val gospelHours = Reminders.list.filter { it.kind == ReminderKind.GOSPEL }
            if (gospelHours.isEmpty()) {
                Suggestion("L’Évangile, chaque matin", "À 7 h 00") {
                    save(Reminder(Reminders.newId(), ReminderKind.GOSPEL, 7, 0))
                }
            } else if (gospelHours.size == 1) {
                val hour = if (gospelHours.first().hour < 12) 13 else 7
                Suggestion("Une deuxième heure pour l’Évangile", "À $hour h 00, si tu ne l’as pas encore lu") {
                    save(Reminder(Reminders.newId(), ReminderKind.GOSPEL, hour, 0))
                }
            }
            if (Reminders.list.none { it.kind == ReminderKind.UNREAD }) {
                Suggestion("Les Évangiles que tu as manqués", "À 19 h 00, après 2 jours sans lire") {
                    save(Reminder(Reminders.newId(), ReminderKind.UNREAD, 19, 0))
                }
            }
            if (Reminders.list.none { it.kind == ReminderKind.SHARE }) {
                Suggestion("Partager l’Évangile", "À 9 h 00, si ce n’est pas déjà fait") {
                    save(Reminder(Reminders.newId(), ReminderKind.SHARE, 9, 0))
                }
            }
            if (Reminders.list.none { it.kind == ReminderKind.COMPLINE }) {
                Suggestion("Les Complies, avant de dormir", "Tous les jours à 21 h 30") {
                    save(Reminder(Reminders.newId(), ReminderKind.COMPLINE, 21, 30))
                }
            }

            if (Reminders.hasGospel) {
                AlertRow(canNotify, canBubble, onTry = {
                    Reminders.tryNow(context)
                    activity.shell.show("Quitte l’application : l’Évangile arrive dans 5 secondes")
                })
            }

            Pill(
                "Créer un rappel",
                { edited = Reminder(0, ReminderKind.GOSPEL, ReminderKind.GOSPEL.defaultHour, 0) },
                Modifier.fillMaxWidth().padding(top = 12.dp),
                Huge.Add,
                PillStyle.FILLED
            )
        }
    }

    edited?.let { reminder ->
        ReminderEditor(
            reminder,
            onDismiss = { edited = null },
            onSave = {
                save(if (it.id == 0) it.copy(id = Reminders.newId()) else it)
                edited = null
            },
            onDelete = {
                Reminders.delete(context, reminder)
                edited = null
                activity.shell.show("Rappel supprimé", "Annuler") { Reminders.save(context, reminder) }
            }
        )
    }
}

@Composable
private fun ReminderCard(reminder: Reminder, onEdit: () -> Unit, onToggle: (Boolean) -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Modifier", onClick = onEdit)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(reminder.timeLabel, style = AelfType.screenTitle, color = if (reminder.isEnabled) colors.ink else colors.inkSoft)
            Text("${reminder.kind.title} · ${reminder.daysLabel.replaceFirstChar { it.lowercase() }}", style = AelfType.body, color = colors.inkSoft)
            reminder.kind.condition?.let { Text(it, style = AelfType.small, color = colors.inkSoft) }
        }
        Toggle(reminder.isEnabled, "${reminder.kind.title}, ${reminder.timeLabel}", onToggle)
    }
    HorizontalDivider(color = colors.line, thickness = 1.dp)
}

@Composable
private fun QuestionRow(onToggle: (Boolean) -> Unit) {
    val colors = Aelf.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(GospelQuestion.TITLE, style = AelfType.cardTitle, color = colors.ink)
            val times = GospelQuestion.times(Reminders.list, Calendar.getInstance().get(Calendar.DAY_OF_WEEK)).map(GospelQuestion::label)
            val hours = if (times.size > 1) times.dropLast(1).joinToString(", ") + " et " + times.last() else times.firstOrNull()
            Text(
                if (hours == null) "Tes rappels s’en occupent déjà." else "Je te le demande à $hours, jusqu’à ce que tu dises oui.",
                style = AelfType.small, color = colors.inkSoft
            )
        }
        Toggle(GospelQuestion.isEnabled, GospelQuestion.TITLE, onToggle)
    }
    HorizontalDivider(color = colors.line, thickness = 1.dp)
}

/** What the reminder looks like, and how to make it float above the other applications. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertRow(canNotify: Boolean, canBubble: Boolean, onTry: () -> Unit) {
    val colors = Aelf.colors
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(co.epitre.aelf_lectures.ui.SmallCardShape)
            .background(colors.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(if (canBubble) "L’Évangile arrive dans une bulle" else "L’Évangile surgit en haut de l’écran", style = AelfType.section, color = colors.ink)
        Text(
            when {
                canBubble -> "Elle flotte au-dessus de tes applications. Touche-la pour lire ou écouter, sans rien quitter."
                GospelBubble.isSupported -> "Il peut aussi flotter dans une bulle, au-dessus de tes applications : choisis « Toutes les conversations » dans les réglages de ton téléphone."
                else -> "Même quand l’application est fermée."
            },
            style = AelfType.small, color = colors.inkSoft
        )
        FlowRow(Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp)) {
            if (canNotify) {
                Pill("Essayer", onTry, icon = Huge.Bell, style = PillStyle.FILLED)
            }
            if (GospelBubble.isSupported && !canBubble) {
                Pill("Activer la bulle", { GospelBubble.openSettings(context) })
            }
        }
    }
}

@Composable
private fun Suggestion(title: String, text: String, onAdd: () -> Unit) {
    ListRow(title, onAdd, text = text, trailing = { Text("Ajouter", style = AelfType.label, color = Aelf.colors.accent) })
}

@Composable
private fun Notice(title: String, text: String, action: String, onAction: () -> Unit) {
    val colors = Aelf.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(co.epitre.aelf_lectures.ui.SmallCardShape)
            .background(colors.surfaceSoft)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, style = AelfType.section, color = colors.ink)
        Text(text, style = AelfType.small, color = colors.inkSoft)
        Pill(action, onAction, Modifier.padding(top = 6.dp), style = PillStyle.LIGHT)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditor(reminder: Reminder, onDismiss: () -> Unit, onSave: (Reminder) -> Unit, onDelete: () -> Unit) {
    val colors = Aelf.colors
    val isNew = reminder.id == 0
    var kind by remember { mutableStateOf(reminder.kind) }
    var days by remember { mutableStateOf(reminder.days) }
    var hour by remember { mutableIntStateOf(reminder.hour) }
    var minute by remember { mutableIntStateOf(reminder.minute) }

    Sheet(if (isNew) "Nouveau rappel" else "Modifier le rappel", onDismiss) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TimeWheel(hour, minute, { newHour, newMinute ->
                    hour = newHour
                    minute = newMinute
                })

                SectionTitle("Quoi ?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderKind.entries.forEach { candidate ->
                        ChoicePill(candidate.title, kind == candidate, {
                            // Suggest a sensible time until the reader chooses their own
                            val isUntouched = isNew && hour == kind.defaultHour && minute == 0
                            kind = candidate
                            if (isUntouched) {
                                hour = candidate.defaultHour
                            }
                        }, icon = candidate.icon)
                    }
                }

                kind.condition?.let { Text("$it.", style = AelfType.small, color = colors.inkSoft) }

                SectionTitle("Quels jours ?")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Reminder.ORDERED_DAYS.forEach { day ->
                        val isSelected = day in days
                        val name = Reminder.DAY_NAMES.getValue(day)
                        Box(
                            Modifier
                                .size(43.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.accent else colors.surfaceSoft)
                                .clickable(role = Role.Checkbox) { days = if (isSelected) days - day else days + day }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = name + if (isSelected) ", choisi" else ""
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(name.take(1).uppercase(), style = AelfType.label, color = if (isSelected) colors.onAccent else colors.ink)
                        }
                    }
                }

                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!isNew) {
                        Pill("Supprimer", onDelete, style = PillStyle.OUTLINED)
                    }
                    Pill(
                        "Enregistrer",
                        { onSave(reminder.copy(kind = kind, hour = hour, minute = minute, days = days, isEnabled = true)) },
                        Modifier.weight(1f),
                        style = PillStyle.FILLED,
                        enabled = days.isNotEmpty()
                    )
                }
            }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    }
    open(context, intent)
}

private fun openAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        open(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()))
    }
}

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

private val ReminderKind.icon: ImageVector
    get() = when (this) {
        ReminderKind.GOSPEL -> Huge.Cross
        ReminderKind.MASS -> Huge.Church
        ReminderKind.TO_READ -> Huge.Bookmark
        ReminderKind.UNREAD -> Huge.Calendar
        ReminderKind.SHARE -> Huge.Share
        else -> what?.let(Hour::of)?.icon ?: Huge.Clock
    }
