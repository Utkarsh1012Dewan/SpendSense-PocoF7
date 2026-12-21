package com.spendsense.poco.data.db

import androidx.room.TypeConverter
import com.spendsense.poco.domain.parser.PaymentMethod
import com.spendsense.poco.domain.parser.RuleMatchType
import com.spendsense.poco.domain.parser.TransactionSource
import com.spendsense.poco.domain.parser.TransactionType

class Converters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.DEBIT)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod =
        runCatching { PaymentMethod.valueOf(value) }.getOrDefault(PaymentMethod.UNKNOWN)

    @TypeConverter
    fun fromTransactionSource(value: TransactionSource): String = value.name

    @TypeConverter
    fun toTransactionSource(value: String): TransactionSource =
        runCatching { TransactionSource.valueOf(value) }.getOrDefault(TransactionSource.MANUAL_CASH)

    @TypeConverter
    fun fromRuleMatchType(value: RuleMatchType): String = value.name

    @TypeConverter
    fun toRuleMatchType(value: String): RuleMatchType =
        runCatching { RuleMatchType.valueOf(value) }.getOrDefault(RuleMatchType.EXACT_ADDRESS)
}
