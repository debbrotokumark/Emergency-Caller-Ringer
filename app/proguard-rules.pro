# Emergency Caller Ringer - ProGuard rules

# Keep BroadcastReceivers (must not be renamed)
-keep public class com.debkk.emergencycallerringer.CallReceiver { *; }
-keep public class com.debkk.emergencycallerringer.BootReceiver { *; }

# Keep Service
-keep public class com.debkk.emergencycallerringer.CallMonitorService { *; }

# Keep utility classes
-keep public class com.debkk.emergencycallerringer.PhoneNumberUtils { *; }
-keep public class com.debkk.emergencycallerringer.PrefsHelper { *; }
-keep public class com.debkk.emergencycallerringer.AudioHelper { *; }
