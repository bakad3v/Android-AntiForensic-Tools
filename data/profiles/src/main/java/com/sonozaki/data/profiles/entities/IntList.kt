package com.sonozaki.data.profiles.entities

import com.sonozaki.encrypteddatastore.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * Class for representing list of user profiles ids.
 *
 * Why do I use encrypted DataStore instead of encrypted database for storing lists of items? SQLCypher, the library for database encryption, encrypts and decrypts data using encryption key stored in the RAM. On some devices it's possible to dump RAM without the root rights and extract the encryption key, as demonstrated in this [post](https://cellebrite.com/en/decrypting-databases-using-ram-dump-health-data/) by the Cellebrite. On the other hand, in this app data is encrypted and decrypted in Android KeyStore, isolated environment where cryptographic operations may be executed safely and keys can't be extracted. It's easier to implement such an encryption with Datastore than with database.
 */
@Serializable
data class IntList(
    val list: @Serializable(with = PersistentListSerializer::class) PersistentList<Int> = persistentListOf()
) {
    fun delete(id: Int): IntList {
        val newList = list.remove(id)
        return IntList(newList)
    }

    fun add(profile: Int): IntList {
        val newList = list.add(profile)
        return IntList(newList)
    }

}
