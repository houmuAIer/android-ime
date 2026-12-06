package com.kazumaproject.markdownhelperkeyboard.converter.candidate

const val CANDIDATE_TYPE_USER_DICTIONARY: Byte = 28
const val CANDIDATE_TYPE_LEARNED_DICTIONARY: Byte = 34
const val QWERTY_GLIDE_CANDIDATE_TYPE: Byte = 45
const val CANDIDATE_TYPE_USER_TEMPLATE: Byte = 46
const val CANDIDATE_TYPE_TIME: Byte = 47
const val CANDIDATE_TYPE_ERA: Byte = 48
const val CANDIDATE_TYPE_CALCULATION: Byte = 49
const val CANDIDATE_TYPE_UNIT_CONVERSION: Byte = 50
const val CANDIDATE_TYPE_UTILITY_LITERAL: Byte = 51
const val CANDIDATE_TYPE_TEXT_MACRO: Byte = 52
const val CANDIDATE_TYPE_FORMULA_UNICODE: Byte = 53
const val CANDIDATE_TYPE_FORMULA_TEX: Byte = 54

/** [atok-style] カナ英数（キー数字・英字・時刻・日付）の候補。選んだものは学習する */
const val CANDIDATE_TYPE_ATOK_EISU: Byte = 97

/** [email-otp] 通知から拾ったワンタイムコード。タップでそのまま commitText する */
const val CANDIDATE_TYPE_OTP: Byte = 98
