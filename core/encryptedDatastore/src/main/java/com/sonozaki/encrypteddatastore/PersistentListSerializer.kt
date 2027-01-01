package com.sonozaki.encrypteddatastore

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

class PersistentListSerializer<T>(elementSerializer: KSerializer<T>) : KSerializer<PersistentList<T>> {
    private val listSerializer = ListSerializer(elementSerializer)

    // Keep the existing descriptor name and JSON array format. The public factory
    // preserves the element type without implementing SerialDescriptor ourselves.
    override val descriptor = SerialDescriptor(
        "kotlinx.serialization.immutable.persistentList",
        listSerializer.descriptor
    )

    override fun serialize(encoder: Encoder, value: PersistentList<T>) =
        listSerializer.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): PersistentList<T> =
        listSerializer.deserialize(decoder).toPersistentList()
}
