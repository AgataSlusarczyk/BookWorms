package com.bookworms.app.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bookworms.app.R
import java.io.File

// A book cover is 2 wide to 3 tall.
private const val CoverAspectRatio = 2f / 3f

// "Change cover" on My copy: take a photo or choose one from the gallery, then crop it to a book's shape.
// onPicked gets the cropped photo (its address in the app's cache). canRemove = the copy has its own photo now,
// so it can go back to the catalog's cover (onRemove). Every way out ends with onDismiss.
@Composable
fun CoverPhotoDialog(
    canRemove: Boolean,
    onPicked: (Uri) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    // rememberSaveable: the camera app may push BookWorms out of memory, and it comes back here.
    var showChoices by rememberSaveable { mutableStateOf(true) }
    var cameraPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
    var toCrop by rememberSaveable { mutableStateOf<Uri?>(null) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) toCrop = cameraPhoto else onDismiss()
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked != null) toCrop = picked else onDismiss()
    }
    val openCamera = {
        val photo = newCameraPhoto(context)
        cameraPhoto = photo
        takePicture.launch(photo)
    }
    // The app has the camera permission for scanning ISBNs, and Android then wants it for taking photos too.
    val askForCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            openCamera()
        } else {
            Toast.makeText(context, R.string.cover_camera_denied, Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }

    val photo = toCrop
    if (photo != null) {
        PhotoCropDialog(
            photo = photo,
            onDone = {
                onPicked(it)
                onDismiss()
            },
            onCancel = onDismiss,
            aspectRatio = CoverAspectRatio,
        )
        return
    }
    if (!showChoices) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cover_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.cover_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        showChoices = false
                        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                        if (allowed) openCamera() else askForCamera.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.cover_take_photo)) }
                TextButton(
                    onClick = {
                        showChoices = false
                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.cover_choose_photo)) }
                if (canRemove) {
                    TextButton(
                        onClick = {
                            onRemove()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.cover_remove)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

// An empty file in the app's cache for the camera app to write the photo to (see file_paths.xml).
// Always the same one – only the newest photo is needed, it's cropped and sent right away.
private fun newCameraPhoto(context: Context): Uri {
    val folder = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(folder, "cover.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}
