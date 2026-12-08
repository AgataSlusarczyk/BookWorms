package com.bookworms.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import com.bookworms.app.data.auth.Session
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.ImportResultDto
import com.bookworms.app.data.network.ProfileApi
import com.bookworms.app.data.network.UpdateProfileRequestDto
import com.bookworms.app.data.network.errorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate

// The logged-in user's own profile.
class ProfileRepository(private val api: ProfileApi = ApiClient.profile) {

    // Asks the server who the user is now and shows it everywhere in the app – e.g. the admin panel appears
    // for someone who was just made an admin, without logging out and in again.
    suspend fun refresh() {
        Session.update(api.me().toCurrentUser())
    }

    // Saves the new name, username and email, and shows them everywhere in the app (see Session).
    // Throws EmailTakenException, UsernameTakenException, InvalidProfileDataException (the server didn't accept a field),
    // and anything else when the server can't be reached.
    suspend fun update(name: String, username: String, email: String) {
        val user = try {
            api.updateProfile(UpdateProfileRequestDto(name = name.trim(), username = username.trim(), email = email.trim()))
        } catch (e: HttpException) {
            throw when (e.code()) {
                409 -> takenException(e)
                400 -> InvalidProfileDataException()
                else -> e
            }
        }
        Session.update(user.toCurrentUser())
    }

    // Sends the photo picked on the phone to the server, and shows it everywhere in the app.
    // Throws InvalidPhotoException when the photo can't be read or the server doesn't take it,
    // and anything else when the server can't be reached.
    suspend fun changePhoto(resolver: ContentResolver, photo: Uri) {
        // Reading and shrinking a big photo takes a moment, so not on the main thread.
        val jpeg = withContext(Dispatchers.IO) { photoJpeg(resolver, photo) }
        val part = MultipartBody.Part.createFormData("photo", "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
        val user = try {
            api.changePhoto(part)
        } catch (e: HttpException) {
            throw if (e.code() == 400 || e.code() == 413) InvalidPhotoException() else e
        }
        Session.update(user.toCurrentUser())
    }

    // Back to the gray circle, everywhere in the app.
    suspend fun removePhoto() {
        Session.update(api.removePhoto().toCurrentUser())
    }

    // Export data: downloads the file and writes it to the place the user picked in the system's "Save as".
    // When it fails, the empty file that "Save as" already made is removed, so no broken file is left behind.
    // Throws whatever went wrong: no server, an error answer, or the place can't be written to.
    suspend fun export(format: ExportFormat, resolver: ContentResolver, target: Uri) {
        try {
            api.export(format.query).use { body ->
                withContext(Dispatchers.IO) {
                    // "wt" = overwrite, in case the user picked a file that's already there.
                    val out = resolver.openOutputStream(target, "wt") ?: throw IOException("Can't write to $target")
                    out.use { body.byteStream().copyTo(it) }
                }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(resolver, target) } }
            throw e
        }
    }

    // Import data: sends the file the user picked (a JSON from Export data) to the server, which adds what's new.
    // Throws InvalidImportFileException, ImportFileTooBigException, and anything else when the server can't be reached.
    suspend fun importData(resolver: ContentResolver, source: Uri): ImportResultDto {
        val bytes = withContext(Dispatchers.IO) { readAtMost(resolver, source, MAX_IMPORT_BYTES) }
        val part = MultipartBody.Part.createFormData(
            "file", "bookworms-export.json", bytes.toRequestBody("application/json".toMediaType()),
        )
        return try {
            api.importData(part)
        } catch (e: HttpException) {
            throw when (e.code()) {
                400 -> InvalidImportFileException(newerApp = e.errorCode() == "UNSUPPORTED_VERSION")
                413 -> ImportFileTooBigException()
                else -> e
            }
        }
    }

    // Stops as soon as the file is bigger than the server takes, so a huge file picked by mistake isn't all read in.
    private fun readAtMost(resolver: ContentResolver, source: Uri, limit: Int): ByteArray {
        val input = resolver.openInputStream(source) ?: throw IOException("Can't read $source")
        return input.use {
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val read = it.read(chunk)
                if (read < 0) break
                out.write(chunk, 0, read)
                if (out.size() > limit) throw ImportFileTooBigException()
            }
            out.toByteArray()
        }
    }

    private companion object {
        // The server's limit for one file (spring.servlet.multipart.max-file-size).
        const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
    }
}

// newerApp = the file is from a newer version of BookWorms than the server knows.
class InvalidImportFileException(val newerApp: Boolean = false) : Exception("Not a file from Export data")

class ImportFileTooBigException : Exception("The file is too big to import")

// The two kinds of file Export data makes. JSON has everything (a backup); CSV has the books as a table.
enum class ExportFormat(val query: String, val mimeType: String) {
    JSON("json", "application/json"),
    CSV("csv", "text/csv");

    // What "Save as" suggests, e.g. bookworms-export-2026-12-08.json – the same name the server gives.
    fun fileName(today: LocalDate = LocalDate.now()): String = "bookworms-export-$today.$query"
}

class InvalidProfileDataException : Exception("The server didn't accept the profile data")
