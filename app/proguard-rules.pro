# Keep readable stack traces for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Required by Retrofit & Gson for generic type resolution, method & parameter annotations
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault

# Official Retrofit rules for R8 full mode (AGP 8+ strips generic signatures otherwise)
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface * extends <1>
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowoptimization,allowshrinking,allowobfuscation class <3>
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking interface retrofit2.Call

# Keep Retrofit service interfaces explicitly
-keep interface com.example.kthealthsync.KalorickeApiService { *; }
-keep interface com.example.kthealthsync.data.remote.GitHubReleaseService { *; }

# Keep Gson TypeToken subclasses and @SerializedName fields
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep Gson DTOs and serialized domain/wear models (field names must match JSON keys)
-keep class com.example.kthealthsync.data.remote.** { *; }
-keep class com.example.kthealthsync.data.nano.CustomFoodParsed { *; }
-keep class com.example.kthealthsync.domain.model.** { *; }
-keep class com.example.kthealthsync.domain.draft.** { *; }
-keep class com.example.kthealthsync.wear.** { *; }

# Keep KalorickeApi.kt DTO classes serialized/deserialized by Gson
-keep class com.example.kthealthsync.LoginRequest { *; }
-keep class com.example.kthealthsync.LoginResponse { *; }
-keep class com.example.kthealthsync.DiaryResponse { *; }
-keep class com.example.kthealthsync.DiaryData { *; }
-keep class com.example.kthealthsync.MealTime { *; }
-keep class com.example.kthealthsync.Foodstuff { *; }
-keep class com.example.kthealthsync.MealListResponse { *; }
-keep class com.example.kthealthsync.MealListItem { *; }
-keep class com.example.kthealthsync.RecipeDetailResponse { *; }
-keep class com.example.kthealthsync.RecipeData { *; }
-keep class com.example.kthealthsync.RecipeContentItem { *; }
-keep class com.example.kthealthsync.AutocompleteResponseItem { *; }
-keep class com.example.kthealthsync.UnitOption { *; }
-keep class com.example.kthealthsync.FoodFormUnitOption { *; }
-keep class com.example.kthealthsync.FoodFormData { *; }
-keep class com.example.kthealthsync.FoodFormResponse { *; }
-keep class com.example.kthealthsync.PersonalMealFormResponse { *; }
-keep class com.example.kthealthsync.AddFoodRequest { *; }
-keep class com.example.kthealthsync.DiaryTimeOptionItem { *; }
-keep class com.example.kthealthsync.AddCustomFoodRequest { *; }
-keep class com.example.kthealthsync.AddFoodResponse { *; }
-keep class com.example.kthealthsync.DiaryActionResponse { *; }
-keep class com.example.kthealthsync.EditDiaryFoodstuffUnitRequest { *; }
-keep class com.example.kthealthsync.OwnNutrientItem { *; }
-keep class com.example.kthealthsync.UserProfileFormData { *; }
-keep class com.example.kthealthsync.UserProfileFormResponse { *; }

# Keep WorkManager workers instantiated via reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
