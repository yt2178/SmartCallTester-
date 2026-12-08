package com.smartcall.tester

import android.content.Context
import android.provider.ContactsContract

object ContactsRepository {

    /**
     * טוען את כל אנשי הקשר מהמכשיר וכן את המספרים הידניים שהוזנו.
     * מסנן כפילויות של אותו מספר, וממזג את מצב הבחירה הנוכחי.
     * מספרים מותאמים אישית (ידניים) מוצגים בראש הרשימה.
     */
    fun loadContacts(context: Context): List<ContactItem> {
        val contactsMap = LinkedHashMap<String, ContactItem>()
        val selectedSet = RulePreferences.getSelectedNumbers(context)

        // 1. טעינת מספרים מותאמים אישית / ידניים (מוצגים בראש הרשימה)
        val customContacts = RulePreferences.getCustomContacts(context)
        for (custom in customContacts) {
            val isSelected = selectedSet.contains(custom.normalizedNumber)
            contactsMap[custom.normalizedNumber] = ContactItem(
                id = -System.currentTimeMillis() - custom.normalizedNumber.hashCode(),
                name = custom.displayName,
                rawNumber = custom.normalizedNumber,
                normalizedNumber = custom.normalizedNumber,
                isSelected = isSelected,
                isCustom = true
            )
        }

        // 2. טעינת אנשי קשר ממסד הנתונים של אנדרואיד
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )

        val cursor = try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE LOCALIZED ASC"
            )
        } catch (_: Exception) {
            null
        }

        cursor?.use { c ->
            val idCol = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val lookupCol = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
            val nameCol = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberCol = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoCol = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

            while (c.moveToNext()) {
                val id = if (idCol >= 0) c.getLong(idCol) else 0L
                val lookupKey = if (lookupCol >= 0) c.getString(lookupCol) else null
                val name = (if (nameCol >= 0) c.getString(nameCol) else null)?.trim() ?: "ללא שם"
                val rawNumber = if (numberCol >= 0) c.getString(numberCol) else ""
                val photoUri = if (photoCol >= 0) c.getString(photoCol) else null

                val normalized = PhoneNormalizer.normalizeIsraeliNumber(rawNumber)
                if (!normalized.isNullOrEmpty()) {
                    if (!contactsMap.containsKey(normalized)) {
                        val isSelected = selectedSet.contains(normalized)
                        contactsMap[normalized] = ContactItem(
                            id = id,
                            name = name,
                            rawNumber = rawNumber,
                            normalizedNumber = normalized,
                            isSelected = isSelected,
                            photoUri = photoUri,
                            isCustom = false,
                            lookupKey = lookupKey
                        )
                    }
                }
            }
        }

        return contactsMap.values.toList()
    }
}
