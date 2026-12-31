// app/src/main/java/com/nerdants/financetracker/data/local/Mappers.kt   (NEW)
package com.nerdants.financetracker.data.local

import com.nerdants.financetracker.data.local.entity.ContactEntity
import com.nerdants.financetracker.data.local.entity.HabitEntity
import com.nerdants.financetracker.domain.contacts.phoneKey
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.domain.model.FrequencyType
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import java.time.LocalDate

fun ContactEntity.toDomain() = Contact(
    id = id, name = name, phone = phone, email = email,
    deviceContactId = deviceContactId, deviceLookupKey = deviceLookupKey,
    source = runCatching { ContactSource.valueOf(source) }.getOrDefault(ContactSource.MANUAL),
    deviceMissing = deviceMissing, createdAt = createdAt, updatedAt = updatedAt
)

fun Contact.toEntity(ownerUid: String) = ContactEntity(
    id = id, ownerUid = ownerUid, name = name, phone = phone, phoneKey = phoneKey(phone), email = email,
    deviceContactId = deviceContactId, deviceLookupKey = deviceLookupKey, source = source.name,
    deviceMissing = deviceMissing, createdAt = createdAt, updatedAt = updatedAt
)

fun HabitEntity.toDomain() = Habit(
    id = id, name = name, iconKey = iconKey, colorArgb = colorArgb,
    schedule = Schedule(
        type = runCatching { FrequencyType.valueOf(frequencyType) }.getOrDefault(FrequencyType.DAILY),
        daysMask = daysMask, timesPerWeek = timesPerWeek
    ),
    reminderMinuteOfDay = reminderMinuteOfDay,
    createdOn = LocalDate.ofEpochDay(createdEpochDay),
    sortOrder = sortOrder
)

fun Habit.toEntity(ownerUid: String) = HabitEntity(
    id = id, ownerUid = ownerUid, name = name, iconKey = iconKey, colorArgb = colorArgb,
    frequencyType = schedule.type.name, daysMask = schedule.daysMask, timesPerWeek = schedule.timesPerWeek,
    reminderMinuteOfDay = reminderMinuteOfDay, createdEpochDay = createdOn.toEpochDay(), sortOrder = sortOrder
)
