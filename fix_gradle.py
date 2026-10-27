import re

file_path = "app/build.gradle.kts"
with open(file_path, "r") as f:
    content = f.read()

# اضافه کردن بخش signingConfigs به داخل android { ... }
signing_configs = """
    signingConfigs {
        create("release") {
            storeFile = file("nader-release.keystore")
            storePassword = "nader123"
            keyAlias = "nader"
            keyPassword = "nader123"
        }
    }
"""
if "signingConfigs {" not in content:
    content = content.replace("android {", "android {\n" + signing_configs)

# اضافه کردن signingConfig به buildTypes برای Release و Debug
build_types = """
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }
"""
# حذف بلوک buildTypes قبلی و جایگزینی با بلوک جدید
content = re.sub(r'buildTypes\s*\{.*?\n    \}', build_types.strip(), content, flags=re.DOTALL)

with open(file_path, "w") as f:
    f.write(content)
print("✅ فایل build.gradle.kts با موفقیت آپدیت شد.")
