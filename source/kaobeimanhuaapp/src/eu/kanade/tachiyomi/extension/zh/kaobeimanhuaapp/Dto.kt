package eu.kanade.tachiyomi.extension.zh.kaobeimanhuaapp

import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import keiyoushi.utils.MarkdownDescription
import keiyoushi.utils.tryParseDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CHINA = ZoneId.of("Asia/Shanghai")

// The API gives resized covers ("1785949380.jpg.328x422.jpg"), the original is without the suffix
private val COVER_SIZE = Regex("""\.\d+x\d+\.\w+$""")

@Serializable
class ResponseDto(
    val code: Int,
    val message: String? = null,
    // Absent on the error answers, including the lockout one
    val results: JsonElement? = null,
)

@Serializable
class ComicListDto(
    private val list: List<ComicDto>,
    private val total: Int,
    private val offset: Int,
) {
    fun toMangasPage() = MangasPage(list.map { it.toSManga() }, offset + list.size < total)
}

@Serializable
class ComicDetailsDto(
    val comic: ComicDto,
    val groups: Map<String, GroupDto> = emptyMap(),
)

@Serializable
class ComicDto(
    private val name: String,
    @SerialName("path_word") private val pathWord: String,
    private val cover: String? = null,
    private val alias: String? = null,
    @Serializable(with = TagListSerializer::class) private val author: List<TagDto> = emptyList(),
    @Serializable(with = TagListSerializer::class) private val theme: List<TagDto> = emptyList(),
    @Serializable(with = TagListSerializer::class) private val females: List<TagDto> = emptyList(),
    @Serializable(with = TagListSerializer::class) private val males: List<TagDto> = emptyList(),
    private val brief: String? = null,
    private val status: ValueDto? = null,
    private val region: ValueDto? = null,
    private val restrict: ValueDto? = null,
) {
    fun toSManga() = SManga.create().apply {
        url = "/comic/$pathWord"
        title = name
        thumbnail_url = cover
    }

    fun toSMangaDetails() = toSManga().apply {
        thumbnail_url = cover?.replace(COVER_SIZE, "")
        author = this@ComicDto.author.joinToString { it.name }.ifEmpty { null }
        genre = (theme + females + males).joinToString { it.name }.ifEmpty { null }
        status = when (this@ComicDto.status?.value) {
            0 -> SManga.ONGOING
            1 -> SManga.COMPLETED
            else -> SManga.UNKNOWN
        }
        description = MarkdownDescription.Builder()
            .info(region?.display, restrict?.display)
            .description(brief)
            .altTitles(alias.orEmpty().split(',').map(String::trim).filter { it.isNotEmpty() && it != name }, "別名")
            .build()
    }
}

@Serializable
class TagDto(
    val name: String,
)

/**
 * The list endpoints name these as objects, the detail endpoint as bare strings.
 */
object TagListSerializer : JsonTransformingSerializer<List<TagDto>>(ListSerializer(TagDto.serializer())) {
    override fun transformDeserialize(element: JsonElement): JsonElement {
        val items = element as? JsonArray ?: return element
        return JsonArray(
            items.mapNotNull { item ->
                when {
                    item is JsonObject -> item
                    item is JsonPrimitive && item.isString -> JsonObject(mapOf("name" to item))
                    else -> null
                }
            },
        )
    }
}

@Serializable
class ValueDto(
    val value: Int,
    val display: String,
)

@Serializable
class GroupDto(
    @SerialName("path_word") val pathWord: String,
    val name: String,
)

@Serializable
class ChapterListDto(
    val list: List<ChapterDto>,
    val total: Int,
)

@Serializable
class ChapterDto(
    private val uuid: String,
    private val name: String,
    @SerialName("comic_path_word") private val comicPathWord: String,
    @SerialName("datetime_created") private val datetimeCreated: String? = null,
) {
    fun toSChapter(group: GroupDto) = SChapter.create().apply {
        url = "$comicPathWord/chapter/$uuid"
        name = if (group.pathWord == "default") this@ChapterDto.name else "${group.name}：${this@ChapterDto.name}"
        date_upload = DateTimeFormatter.ISO_LOCAL_DATE.tryParseDate(datetimeCreated, CHINA)
    }
}

@Serializable
class ChapterPagesDto(
    private val chapter: ChapterContentDto = ChapterContentDto(),
    @SerialName("is_lock") private val isLock: Boolean = false,
    @SerialName("is_vip") private val isVip: Boolean = false,
) {
    fun toPages(): List<String> {
        if (chapter.contents.isEmpty()) {
            if (isLock || isVip) throw Exception("此章節需要登入或付費後才能閱讀")
            throw Exception("此章節沒有可閱讀的內容")
        }
        // `words` gives each image its page number: sort the pairs, then read the images in order
        val order = chapter.words.takeIf {
            it.size == chapter.contents.size && it.all { word -> word >= 0 } && it.toSet().size == it.size
        }
        if (order == null) return chapter.contents.map { it.url }
        return order.zip(chapter.contents).sortedBy { it.first }.map { it.second.url }
    }
}

@Serializable
class ChapterContentDto(
    val contents: List<ImageDto> = emptyList(),
    val words: List<Int> = emptyList(),
)

@Serializable
class ImageDto(
    val url: String,
)
