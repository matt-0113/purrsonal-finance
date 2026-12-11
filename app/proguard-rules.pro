# Room, Hilt, Compose and Navigation ship their own keep rules.
# Enum names are stored in the database and backup files (TransactionType, RepeatUnit):
# keep them so R8 cannot rename the constants.
-keepclassmembers enum dev.matt.purrsonalfinance.** { *; }
