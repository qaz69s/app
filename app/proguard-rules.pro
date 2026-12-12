-keep class com.tianse.almanac.** { *; }
# lunar 内部用反射/静态表较少，但保守起见整体保留，避免 R8 误删节假日等数据
-keep class com.nlf.calendar.** { *; }
-dontwarn **
