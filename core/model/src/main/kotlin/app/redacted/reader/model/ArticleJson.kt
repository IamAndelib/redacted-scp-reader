package app.redacted.reader.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * The format articles are published and saved in. An app that meets something added after it was built, such as a new
 * block type, reads it as "unsupported" or "other" instead of failing on the whole article.
 */
val ArticleJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    serializersModule = SerializersModule {
        polymorphic(Block::class) { defaultDeserializer { UnknownBlock } }
        polymorphic(Span::class) { defaultDeserializer { UnknownSpan } }
    }
}

private object UnknownBlock : JsonTransformingSerializer<Block.Unsupported>(Block.Unsupported.serializer()) {
    override fun transformDeserialize(element: JsonElement) = JsonObject(mapOf("html" to JsonPrimitive("")))
}

private object UnknownSpan : JsonTransformingSerializer<Span.Unsupported>(Span.Unsupported.serializer()) {
    override fun transformDeserialize(element: JsonElement) = JsonObject(emptyMap())
}

/** Json's own handling of unknown values covers single properties, not the items of a set. */
internal object ArticleFlagSerializer : KSerializer<ArticleFlag> {
    override val descriptor = PrimitiveSerialDescriptor("ArticleFlag", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: ArticleFlag) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): ArticleFlag {
        val name = decoder.decodeString()
        return ArticleFlag.entries.find { it.name == name } ?: ArticleFlag.UNKNOWN
    }
}
