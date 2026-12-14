package app.pokihelp.core.data.sprites

import coil3.map.Mapper
import coil3.request.Options
import java.io.File

/** Sends a Showdown sprite URL to its saved file, so Coil reads the disk instead of the network. Anything else passes through. */
class SpriteFileMapper(private val store: SpriteStore) : Mapper<String, File> {
    override fun map(data: String, options: Options): File? = store.localFile(data)
}
