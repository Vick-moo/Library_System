package com.example.librarysystem.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.librarysystem.ui.components.LibraryTopAppBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    loggedInEmail: String?,
    roles: Set<String>,
    onGoLogin: () -> Unit,
    onLogout: () -> Unit,
    staffRole: String? = null,
    staffMode: Boolean = false,
    onSwitchMode: () -> Unit = {},
    onOpenReadingLists: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    fullName: String? = null,
    accountStatus: String? = null
) {
    val isStudent = "student" in roles
    val canSwitch = staffRole != null && isStudent

    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = if (staffMode) "Staff profile" else "Profile",
                actions = {
                    if (loggedInEmail != null) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Menu, contentDescription = "Settings")
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (loggedInEmail == null) {
                GuestProfile(onGoLogin = onGoLogin)
            } else {
                IdentityCard(
                    fullName = fullName,
                    email = loggedInEmail,
                    isStudent = isStudent,
                    staffRole = staffRole,
                    staffMode = staffMode,
                    accountStatus = accountStatus
                )

                if (accountStatus != null && accountStatus != "active") {
                    StatusWarning(accountStatus)
                }

                if (isStudent) {
                    SectionLabel("Your library")
                    MenuCard {
                        MenuRow(
                            icon = Icons.Filled.Bookmark,
                            title = "My reading lists",
                            subtitle = "Private lists — only you can see them",
                            onClick = onOpenReadingLists
                        )
                    }
                }

                SectionLabel("Session")
                MenuCard {
                    if (canSwitch) {
                        MenuRow(
                            icon = Icons.Filled.SwapHoriz,
                            title = if (staffMode) "Switch to student view" else "Switch to staff panel",
                            subtitle = if (staffMode) "Browse and borrow as a student"
                            else "Issue loans, manage the catalogue",
                            onClick = onSwitchMode
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    MenuRow(
                        icon = Icons.Filled.PowerSettingsNew,
                        title = "Log out",
                        subtitle = null,
                        onClick = onLogout,
                        danger = true
                    )
                }

                if (staffMode) {
                    Text(
                        "Signed in with staff permissions. Actions are recorded against your staff number.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

// ---- Guest ------------------------------------------------------------------

@Composable
private fun GuestProfile(onGoLogin: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Browsing as guest",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Log in to borrow books, join reservation queues and keep your own reading lists.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(18.dp))
            Button(onClick = onGoLogin, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log in / Register")
            }
        }
    }

    SectionLabel("What you get with an account")
    MenuCard {
        GuestBenefit(Icons.Filled.MenuBook, "Borrow and return", "Your loans, due dates and fines in one place")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        GuestBenefit(Icons.Filled.Bookmark, "Reserve a book", "Join the queue when every copy is out")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        GuestBenefit(Icons.Filled.EventSeat, "Book a seat", "Study rooms and seats by the hour")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        GuestBenefit(Icons.Filled.Star, "Review what you read", "Rate books and help other students choose")
    }
}

@Composable
private fun GuestBenefit(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, muted = true)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---- Signed in --------------------------------------------------------------

@Composable
private fun IdentityCard(
    fullName: String?,
    email: String,
    isStudent: Boolean,
    staffRole: String?,
    staffMode: Boolean,
    accountStatus: String?
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        initials(fullName, email),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        fullName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (accountStatus == null || accountStatus == "active") {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Account active",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = statusLabel(accountStatus),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isStudent) Pill("Student")
                staffRole?.let { Pill("Staff · ${it.replaceFirstChar { c -> c.uppercase() }}") }
                if (staffMode) Pill("Staff mode", emphasised = true)
            }
        }
    }
}

@Composable
private fun Pill(text: String, emphasised: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (emphasised) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (emphasised) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

// ---- Building blocks --------------------------------------------------------

@Composable
private fun StatusWarning(status: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Membership ${statusLabel(status).lowercase()}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                statusMessage(status),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

private fun statusLabel(status: String): String = when (status) {
    "pending" -> "Pending"
    "expired" -> "Expired"
    "suspended" -> "Suspended"
    "active" -> "Active"
    else -> status.replaceFirstChar { it.uppercase() }
}

private fun statusMessage(status: String): String = when (status) {
    "pending" -> "You can browse the catalogue, but borrowing, reservations and reviews stay locked until library staff approve your membership."
    "expired" -> "You can still sign in, view your history and update your contact details, but you cannot borrow, reserve or review."
    "suspended" -> "Borrowing, reservations and reviews are locked. Please speak to the staff at the library counter."
    else -> "Some actions are unavailable while your membership is $status."
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun MenuCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, danger = danger)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!danger) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector, muted: Boolean = false, danger: Boolean = false) {
    val background = when {
        danger -> MaterialTheme.colorScheme.errorContainer
        muted -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val tint = when {
        danger -> MaterialTheme.colorScheme.onErrorContainer
        muted -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Box(
        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** "Jason Choong" -> "JC", "jasonchoong0985@..." -> "JA". */
private fun initials(fullName: String?, email: String): String {
    val source = fullName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
    val parts = source.split(" ", ".", "_", "-").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.isNotEmpty() -> parts[0].take(2).uppercase()
        else -> "?"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequireLoginScreen(onGoLogin: () -> Unit) {
    Scaffold(
        topBar = { LibraryTopAppBar(title = "Login required") },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Please login to continue.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onGoLogin, modifier = Modifier.fillMaxWidth()) {
                Text("Login")
            }
        }
    }
}
