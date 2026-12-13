package com.cuscus.ffmpeggui.speech

import android.content.Context
import android.text.format.Formatter
import com.cuscus.ffmpeggui.R
import com.cuscus.ffmpeggui.core.model.InstallWeights
import com.cuscus.ffmpeggui.dub.DubModel
import com.cuscus.ffmpeggui.dub.DubModelStore
import com.cuscus.ffmpeggui.cutout.CutoutModel
import com.cuscus.ffmpeggui.cutout.CutoutModelStore
import com.cuscus.ffmpeggui.cutout.CutoutVariant
import com.cuscus.ffmpeggui.cutout.RefineModel
import com.cuscus.ffmpeggui.marking.MarkerModel
import com.cuscus.ffmpeggui.voice.StemModels
import com.cuscus.ffmpeggui.erase.EraseModel
import com.cuscus.ffmpeggui.erase.EraseVariant
import com.cuscus.ffmpeggui.ui.expressive.ModelInstallUi
import java.io.File

/**
 * The models the editor's tools can get for themselves: from where they are
 * published, with the bytes counted, into the store that already knows how to
 * unpack and check them.
 *
 * One place, so a tool's panel is given a [ModelInstallUi] and nothing else: the
 * sizes, the shapes and the temporary folders are all here, next to the model
 * catalogues they come from.
 */
object ModelInstalls {

    /**
     * The magic eraser's model for [variant], into [store] (the one the editor
     * already keeps for that variant).
     */
    fun eraser(context: Context, variant: EraseVariant, store: SpeechModelStore): ModelInstallUi {
        val model = EraseModel.of(variant)
        val appContext = context.applicationContext
        val folderOnDisk = File(appContext.filesDir, "model-download/" + model.folder.replace('/', '-'))
        val installer = ModelInstaller(appContext, folderOnDisk)
        return ModelInstallUi(
            title = appContext.getString(R.string.work_model_erase_title, model.name),
            sizeText = Formatter.formatShortFileSize(appContext, model.installedBytes),
            state = installer.state,
            onStart = {
                installer.start(
                    downloads = model.downloads.map { it.file to it.url },
                    shape = ModelInstaller.Shape.FILES,
                    temp = folderOnDisk,
                    expectedBytes = model.installedBytes,
                    store = store.state,
                    stopStore = store::stop,
                    install = { uris -> store.import(uris) },
                )
            },
            onCancel = { installer.stop() },
            weights = InstallWeights.FILES,
            partBytes = installer.partBytes,
            note = installer.note,
            onDeletePart = { installer.discardParts() },
        )
    }

    fun files(context: Context, title: String, model: SpeechModel, store: SpeechModelStore): ModelInstallUi =
        fileCard(context, title, model.folder, model.downloads.map { it.file to it.url },
            model.files.filter { file -> model.downloads.any { it.file == file.name } }
                .map { it.bytes }.takeIf { it.isNotEmpty() && it.all { bytes -> bytes != null } }
                ?.sumOf { it ?: 0L }, store.state, store::stop, store::import)

    fun cutout(
        context: Context,
        model: com.cuscus.ffmpeggui.cutout.CutoutModel,
        store: com.cuscus.ffmpeggui.cutout.CutoutModelStore,
    ): ModelInstallUi = fileCard(
        context, context.getString(R.string.work_model_cutout_title, model.name), model.folder,
        listOf(model.fileName to model.downloadUrl), model.bytes, store.state, store::stop,
        { uris -> uris.firstOrNull()?.let(store::import) },
    )

    fun translation(
        context: Context,
        repo: String,
        store: com.cuscus.ffmpeggui.translate.TranslationModelStore,
        state: kotlinx.coroutines.flow.StateFlow<SpeechModelStore.State>,
    ): ModelInstallUi {
        val opus = com.cuscus.ffmpeggui.translate.OpusMt
        require(opus.isRepo(repo))
        val downloads = com.cuscus.ffmpeggui.translate.OpusMt.Kind.entries
        return fileCard(context, repo, "translation-" + repo, downloads.filter { !it.optional }.map {
            it.fileName to "${opus.page(repo)}/resolve/main/${it.path}?download=true"
        }, null, state, store::stop, { files ->
            store.import(files, repo)
        })
    }

    private fun fileCard(
        context: Context,
        title: String,
        folder: String,
        downloads: List<Pair<String, String>>,
        bytes: Long?,
        state: kotlinx.coroutines.flow.StateFlow<SpeechModelStore.State>,
        stopStore: () -> Unit,
        importFiles: (List<android.net.Uri>) -> Unit,
    ): ModelInstallUi {
        val app = context.applicationContext
        val folderOnDisk = File(app.filesDir, "model-download/" + folder.replace('/', '-'))
        val installer = ModelInstaller(app, folderOnDisk)
        return ModelInstallUi(
            title = title,
            sizeText = bytes?.let { Formatter.formatShortFileSize(app, it) } ?: app.getString(R.string.model_install_size_unknown),
            state = installer.state,
            onStart = {
                installer.start(downloads, ModelInstaller.Shape.FILES,
                    folderOnDisk, bytes, state, stopStore = stopStore, install = importFiles)
            },
            onCancel = installer::stop,
            partBytes = installer.partBytes,
            note = installer.note,
            onDeletePart = { installer.discardParts() },
        )
    }

    /** The dubbing voice, one archive, into [store] (the editor's own). */
    fun dub(context: Context, store: DubModelStore): ModelInstallUi {
        val appContext = context.applicationContext
        val folderOnDisk = File(appContext.filesDir, "model-download/kokoro")
        val installer = ModelInstaller(appContext, folderOnDisk)
        return ModelInstallUi(
            title = appContext.getString(R.string.work_model_dub_title, DubModel.NAME),
            sizeText = Formatter.formatShortFileSize(appContext, DubModel.ARCHIVE_BYTES),
            state = installer.state,
            onStart = {
                installer.start(
                    downloads = listOf(DubModel.ARCHIVE_NAME to DubModel.ARCHIVE_URL),
                    shape = ModelInstaller.Shape.ARCHIVE,
                    temp = folderOnDisk,
                    expectedBytes = DubModel.ARCHIVE_BYTES,
                    store = store.state,
                    stopStore = store::stop,
                    install = { uris -> uris.firstOrNull()?.let(store::import) },
                )
            },
            onCancel = { installer.stop() },
            weights = InstallWeights.ARCHIVE,
            partBytes = installer.partBytes,
            note = installer.note,
            onDeletePart = { installer.discardParts() },
        )
    }
}

/**
 * The download cards of one feature, made once and kept.
 *
 * A card holds a download in flight, the bytes already on the phone and the line that says it is
 * carrying on from them, so it has to outlive the recomposition that shows it: built inside a
 * composable it would be a new card every time anything changed, and the progress would start
 * again at nothing. Ask for the same model and the same card comes back.
 */
class InstallCards(context: Context) {

    private val app = context.applicationContext
    private val cards = HashMap<String, ModelInstallUi>()

    /** The magic eraser's card for [variant], kept while the app lives. */
    fun eraser(variant: EraseVariant, store: SpeechModelStore): ModelInstallUi =
        cards.getOrPut("erase:" + variant.name) { ModelInstalls.eraser(app, variant, store) }

    /** The dubbing model's card, kept while the app lives. */
    fun dub(store: DubModelStore): ModelInstallUi =
        cards.getOrPut("dub") { ModelInstalls.dub(app, store) }

    /** A model that arrives as its own files, kept while the app lives. */
    private fun files(title: String, model: SpeechModel, store: SpeechModelStore): ModelInstallUi =
        cards.getOrPut("files:" + model.folder) { ModelInstalls.files(app, title, model, store) }

    /** The speech model (subtitles), kept while the app lives. */
    fun speech(store: SpeechModelStore): ModelInstallUi =
        files(app.getString(R.string.smart_model_title), SpeechModel.PARAKEET, store)

    /** The cut-out model of [variant], kept while the app lives. */
    fun cutout(variant: CutoutVariant, store: CutoutModelStore): ModelInstallUi =
        cards.getOrPut("cutout:" + variant.name) { ModelInstalls.cutout(app, CutoutModel.of(variant), store) }

    /** The corrector that follows the finger (EdgeTAM), kept while the app lives. */
    fun refine(store: SpeechModelStore): ModelInstallUi =
        cards.getOrPut("refine") { ModelInstalls.files(app, app.getString(R.string.refine_model_title, RefineModel.NAME), RefineModel.FILES, store) }

    /** The Bandit build chosen for setting a voice apart, kept while the app lives. */
    fun voice(build: StemModels.BanditBuild, store: SpeechModelStore): ModelInstallUi =
        cards.getOrPut("voice:" + build.name) {
            val scene = StemModels.scene(build)
            ModelInstalls.files(app, app.getString(R.string.voice_model_title, scene.name), scene, store)
        }

    /** Spleeter's five stems, kept while the app lives. */
    fun instruments(store: SpeechModelStore): ModelInstallUi =
        cards.getOrPut("instruments") {
            ModelInstalls.files(app, app.getString(R.string.stems_instruments_model_title, StemModels.SPLEETER_NAME), StemModels.INSTRUMENTS, store)
        }

    /** The invisible AI marks' files, kept while the app lives. */
    fun marks(store: SpeechModelStore): ModelInstallUi =
        cards.getOrPut("marks") { ModelInstalls.files(app, app.getString(R.string.marks_files_title), MarkerModel.FILES, store) }
}
