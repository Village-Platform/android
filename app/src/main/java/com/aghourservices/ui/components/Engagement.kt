package com.aghourservices.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.repository.FavoriteKind
import com.aghourservices.data.repository.isFavorite
import com.aghourservices.data.repository.withEngagement
import kotlinx.coroutines.launch

/**
 * Favorites and reactions from any screen, with the same rules everywhere: a guest is told why and
 * sent to sign in ([onLogin]); a signed-in user's change shows at once (EngagementRepository keeps it
 * for every screen) and a failure is shown as a toast. The server decides who may do what (`can`).
 */
@Stable
class EngagementActions internal constructor(
    private val signedIn: () -> Boolean,
    private val login: (String) -> Unit,
    private val run: (suspend () -> ApiResult<*>) -> Unit,
    private val container: com.aghourservices.di.AppContainer,
    private val messages: Messages,
) {
    internal data class Messages(val toSave: String, val toReact: String, val toComment: String)

    fun toggleFavorite(kind: FavoriteKind, id: Long, current: Boolean) {
        if (!signedIn()) return login(messages.toSave)
        run { container.engagement.setFavorite(kind, id, !current) }
    }

    /** [reaction] null takes the user's reaction back. */
    fun react(article: ArticleDto, reaction: Reaction?) {
        if (!signedIn()) return login(messages.toReact)
        run { container.engagement.react(article.id, reaction?.key) }
    }

    /** Runs [open] for a signed-in user; a guest is asked to sign in first. */
    fun requireSignIn(open: () -> Unit) {
        if (signedIn()) open() else login(messages.toComment)
    }
}

@Composable
fun rememberEngagementActions(onLogin: () -> Unit): EngagementActions {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val currentUser by rememberUpdatedState(user)
    val currentOnLogin by rememberUpdatedState(onLogin)
    val messages = EngagementActions.Messages(
        toSave = stringResource(R.string.login_to_save),
        toReact = stringResource(R.string.login_to_react),
        toComment = stringResource(R.string.login_to_comment),
    )
    return remember(container, messages) {
        EngagementActions(
            signedIn = { currentUser != null },
            login = { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                currentOnLogin()
            },
            run = { call ->
                scope.launch {
                    val result = call()
                    if (result is ApiResult.Failure) Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
            },
            container = container,
            messages = messages,
        )
    }
}

/** [article] with this run's reactions, comment counts and favorites applied (recomposes on change). */
@Composable
fun withLiveEngagement(article: ArticleDto): ArticleDto {
    val engagement = appContainer().engagement
    val reactions by engagement.reactions.collectAsStateWithLifecycle()
    val counts by engagement.commentCounts.collectAsStateWithLifecycle()
    val favorites by engagement.favorites.collectAsStateWithLifecycle()
    return article.withEngagement(reactions, counts, favorites)
}

/** Whether [firm] is in the user's favorites, with this run's changes applied. */
@Composable
fun isFavoriteNow(firm: FirmDto): Boolean {
    val favorites by appContainer().engagement.favorites.collectAsStateWithLifecycle()
    return favorites.isFavorite(FavoriteKind.Firm, firm.id, firm.isFavorite)
}
