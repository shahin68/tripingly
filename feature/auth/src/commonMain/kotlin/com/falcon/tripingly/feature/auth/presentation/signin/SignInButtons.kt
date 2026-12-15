package com.falcon.tripingly.feature.auth.presentation.signin

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.auth.presentation.signin.SignInViewModel.Method

/*
 * Apple's and Google's own sign-in button styles, which their rules ask for (Shahin, 2026-12-14):
 * - Apple (Human Interface Guidelines, Sign in with Apple): black with a white logo and text on a light screen, white
 *   with black on a dark one, the Apple logo before the words.
 * - Google (Sign in with Google branding): white with a grey edge and the four-colour G on a light screen, #131314
 *   with a lighter edge on a dark one; the G is never recoloured.
 * Both keep the app's pill shape and height. The tapped button swaps its logo for a spinner and keeps its colours; the
 * others dim, so nothing changes size or place.
 */

/** Sign in with Apple, black on a light screen and white on a dark one. */
@Composable
internal fun AppleSignInButton(text: String, onClick: () -> Unit, signingIn: Method?, modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.extendedColors.isDark
    SignInButton(
        text = text,
        logo = AppleLogo,
        logoTint = null,
        container = if (isDark) Color.White else Color.Black,
        content = if (isDark) Color.Black else Color.White,
        border = null,
        method = Method.APPLE,
        signingIn = signingIn,
        onClick = onClick,
        modifier = modifier,
    )
}

/** Continue with Google, white with the four-colour G on a light screen and Google's near-black on a dark one. */
@Composable
internal fun GoogleSignInButton(text: String, onClick: () -> Unit, signingIn: Method?, modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.extendedColors.isDark
    SignInButton(
        text = text,
        logo = GoogleLogo,
        logoTint = Color.Unspecified,
        container = if (isDark) GoogleDarkFill else Color.White,
        content = if (isDark) GoogleDarkText else GoogleLightText,
        border = BorderStroke(1.dp, if (isDark) GoogleDarkStroke else GoogleLightStroke),
        method = Method.GOOGLE,
        signingIn = signingIn,
        onClick = onClick,
        modifier = modifier,
    )
}

/** How see-through a sign-in option is: dimmed while another one runs. */
internal fun dimmedAlpha(signingIn: Method?, method: Method): Float = if (signingIn != null && signingIn != method) DIMMED_ALPHA else 1f

/**
 * [logoTint] null tints the logo with [content]; [Color.Unspecified] keeps its own colours (Google's G). Taps wait while
 * any sign-in runs, but the colours never switch to Material's disabled ones: only the dim animates.
 */
@Composable
private fun SignInButton(
    text: String,
    logo: ImageVector,
    logoTint: Color?,
    container: Color,
    content: Color,
    border: BorderStroke?,
    method: Method,
    signingIn: Method?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(dimmedAlpha(signingIn, method), label = "sign-in button dim")
    Button(
        onClick = onClick,
        enabled = signingIn == null,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content,
        ),
        border = border,
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.large),
        modifier = modifier.heightIn(min = ButtonHeight).graphicsLayer { this.alpha = alpha },
    ) {
        Box(Modifier.size(LogoSize), contentAlignment = Alignment.Center) {
            if (signingIn == method) {
                CircularProgressIndicator(modifier = Modifier.size(SpinnerSize), strokeWidth = 2.dp, color = content)
            } else {
                Icon(logo, contentDescription = null, tint = logoTint ?: content, modifier = Modifier.size(LogoSize))
            }
        }
        Spacer(Modifier.width(MaterialTheme.spacing.small))
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

private const val DIMMED_ALPHA = 0.38f
private val ButtonHeight = 56.dp
private val LogoSize = 20.dp
private val SpinnerSize = 18.dp

// Google's sign-in branding colours.
private val GoogleLightText = Color(0xFF1F1F1F)
private val GoogleLightStroke = Color(0xFF747775)
private val GoogleDarkFill = Color(0xFF131314)
private val GoogleDarkText = Color(0xFFE3E3E3)
private val GoogleDarkStroke = Color(0xFF8E918F)

/** Google's four-colour G, as in its branding kit (48 × 48). */
private val GoogleLogo: ImageVector by lazy {
    ImageVector.Builder(name = "GoogleG", defaultWidth = 20.dp, defaultHeight = 20.dp, viewportWidth = 48f, viewportHeight = 48f)
        .addPath(addPathNodes("M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"), fill = SolidColor(Color(0xFFEA4335)))
        .addPath(addPathNodes("M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"), fill = SolidColor(Color(0xFF4285F4)))
        .addPath(addPathNodes("M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"), fill = SolidColor(Color(0xFFFBBC05)))
        .addPath(addPathNodes("M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"), fill = SolidColor(Color(0xFF34A853)))
        .build()
}

/**
 * The Apple logo from Apple's own "Sign in with Apple" logo files (Apple Design Resources, which the Human Interface
 * Guidelines point to for custom buttons), cut to the logo itself and tinted by the button. Shown only on iPhone.
 */
private val AppleLogo: ImageVector by lazy {
    ImageVector.Builder(name = "Apple", defaultWidth = 15.dp, defaultHeight = 19.dp, viewportWidth = 15f, viewportHeight = 19f)
        // Apple's file draws the logo in a 56 × 56 square; this moves it to the corner so the logo fills the icon.
        .addGroup(translationX = -20.5f, translationY = -16f)
        .addPath(
            addPathNodes(
                "M28.2226,20.3846 C29.0546,20.3846 30.0976,19.8048 30.7187,19.0317 C31.2812,18.3312 31.6914,17.3528 " +
                    "31.6914,16.3744 C31.6914,16.2415 31.6796,16.1087 31.6562,16 C30.7304,16.0362 29.6171,16.6401 28.9492,17.4494 " +
                    "C28.4218,18.0654 27.9414,19.0317 27.9414,20.0222 C27.9414,20.1671 27.9648,20.3121 27.9765,20.3604 " +
                    "C28.0351,20.3725 28.1289,20.3846 28.2226,20.3846 Z M25.2929,35 C26.4296,35 26.9335,34.2148 28.3515,34.2148 " +
                    "C29.7929,34.2148 30.1093,34.9758 31.375,34.9758 C32.6171,34.9758 33.4492,33.7921 34.2343,32.6325 " +
                    "C35.1132,31.3038 35.4765,29.9993 35.5,29.9389 C35.4179,29.9148 33.0390,28.9122 33.0390,26.0979 " +
                    "C33.0390,23.6579 34.9140,22.5588 35.0195,22.4742 C33.7773,20.6382 31.8906,20.5899 31.375,20.5899 " +
                    "C29.9804,20.5899 28.8437,21.4596 28.1289,21.4596 C27.3554,21.4596 26.3359,20.6382 25.1289,20.6382 " +
                    "C22.8320,20.6382 20.5,22.5950 20.5,26.2911 C20.5,28.5861 21.3671,31.0139 22.4335,32.5842 C23.3476,33.9129 " +
                    "24.1445,35 25.2929,35 Z",
            ),
            fill = SolidColor(Color.Black),
        )
        .clearGroup()
        .build()
}

@Composable
private fun SignInButtonsPreviewContent(signingIn: Method?) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(MaterialTheme.spacing.large), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
            AppleSignInButton("Sign in with Apple", {}, signingIn, Modifier.fillMaxWidth())
            GoogleSignInButton("Continue with Google", {}, signingIn, Modifier.fillMaxWidth())
        }
    }
}

@Preview
@Composable
private fun SignInButtonsPreview() = TripinglyTheme { SignInButtonsPreviewContent(signingIn = null) }

@Preview
@Composable
private fun SignInButtonsDarkSigningInPreview() = TripinglyTheme(darkTheme = true) { SignInButtonsPreviewContent(signingIn = Method.GOOGLE) }
