package com.example.auth

import com.example.model.GlobalLanguage

data class SignUpUiStrings(
    val screenTitle: String,
    val screenSubtitle: String,
    val fullNameLabel: String,
    val fullNamePlaceholder: String,
    val emailLabel: String,
    val emailPlaceholder: String,
    val passwordLabel: String,
    val confirmPasswordLabel: String,
    val showPasswordDesc: String,
    val hidePasswordDesc: String,
    val submitButton: String,
    val orContinueWith: String,
    val continueWithGoogleButton: String,
    val alreadyHaveAccountButton: String,
    val backButtonDesc: String,
    val emptyNameError: String,
    val invalidEmailError: String,
    val shortPasswordError: String,
    val passwordMismatchError: String,
    val providerDisabledHint: String
)

object SignUpStrings {
    fun of(language: GlobalLanguage): SignUpUiStrings = when (language) {
        GlobalLanguage.ARABIC -> SignUpUiStrings(
            screenTitle = "إنشاء حساب جديد",
            screenSubtitle = "أنشئ حسابك في Madar عبر مصادقة فايربيس لمزامنة محتواك عالمياً.",
            fullNameLabel = "الاسم الكامل",
            fullNamePlaceholder = "مثال: حمزة الحريقي",
            emailLabel = "البريد الإلكتروني",
            emailPlaceholder = "name@example.com",
            passwordLabel = "كلمة المرور (6 أحرف على الأقل)",
            confirmPasswordLabel = "تأكيد كلمة المرور",
            showPasswordDesc = "إظهار كلمة المرور",
            hidePasswordDesc = "إخفاء كلمة المرور",
            submitButton = "إنشاء الحساب الآن",
            orContinueWith = "أو أنشئ حسابك مباشرة عبر",
            continueWithGoogleButton = "المتابعة بحساب Google (المفعّل)",
            alreadyHaveAccountButton = "لديك حساب بالفعل؟ تسجيل الدخول",
            backButtonDesc = "العودة إلى شاشة البداية",
            emptyNameError = "يرجى إدخال الاسم الكامل (حرفان على الأقل).",
            invalidEmailError = "يرجى إدخال بريد إلكتروني صحيح.",
            shortPasswordError = "يجب أن تتكون كلمة المرور من 6 أحرف على الأقل.",
            passwordMismatchError = "كلمتا المرور غير متطابقتين.",
            providerDisabledHint = "التسجيل بالبريد وكلمة المرور غير مفعّل في لوحة Firebase بعد. يمكنك المتابعة فوراً بزر Google أدناه."
        )
        GlobalLanguage.PERSIAN -> SignUpUiStrings(
            screenTitle = "ایجاد حساب کاربری جدید",
            screenSubtitle = "حساب Madar خود را با احراز هویت Firebase بسازید.",
            fullNameLabel = "نام کامل",
            fullNamePlaceholder = "نام و نام خانوادگی",
            emailLabel = "ایمیل",
            emailPlaceholder = "name@example.com",
            passwordLabel = "رمز عبور (حداقل ۶ کاراکتر)",
            confirmPasswordLabel = "تأیید رمز عبور",
            showPasswordDesc = "نمایش رمز عبور",
            hidePasswordDesc = "پنهان کردن رمز عبور",
            submitButton = "ایجاد حساب",
            orContinueWith = "یا ادامه مستقیم با",
            continueWithGoogleButton = "ادامه با حساب Google",
            alreadyHaveAccountButton = "قبلاً حساب دارید؟ ورود",
            backButtonDesc = "بازگشت",
            emptyNameError = "لطفاً نام کامل خود را وارد کنید (حداقل ۲ حرف).",
            invalidEmailError = "لطفاً یک ایمیل معتبر وارد کنید.",
            shortPasswordError = "رمز عبور باید حداقل ۶ کاراکتر باشد.",
            passwordMismatchError = "رمزهای عبور مطابقت ندارند.",
            providerDisabledHint = "ورود با ایمیل در Firebase فعال نیست؛ از دکمه Google در زیر استفاده کنید."
        )
        else -> SignUpUiStrings(
            screenTitle = when (language) {
                GlobalLanguage.FRENCH -> "Créer un compte"
                GlobalLanguage.SPANISH -> "Crear cuenta"
                GlobalLanguage.GERMAN -> "Konto erstellen"
                GlobalLanguage.ITALIAN -> "Crea account"
                GlobalLanguage.PORTUGUESE -> "Criar conta"
                GlobalLanguage.TURKISH -> "Hesap Oluştur"
                GlobalLanguage.INDONESIAN -> "Buat Akun Baru"
                GlobalLanguage.RUSSIAN -> "Создать аккаунт"
                GlobalLanguage.CHINESE -> "创建新账号"
                GlobalLanguage.HINDI -> "नया खाता बनाएँ"
                else -> "Create New Account"
            },
            screenSubtitle = "Create your Madar account with Firebase Authentication to sync across devices.",
            fullNameLabel = "Full Name",
            fullNamePlaceholder = "Your full name",
            emailLabel = "Email Address",
            emailPlaceholder = "name@example.com",
            passwordLabel = "Password (at least 6 characters)",
            confirmPasswordLabel = "Confirm Password",
            showPasswordDesc = "Show password",
            hidePasswordDesc = "Hide password",
            submitButton = when (language) {
                GlobalLanguage.FRENCH -> "Créer le compte"
                GlobalLanguage.SPANISH -> "Crear cuenta ahora"
                GlobalLanguage.GERMAN -> "Konto jetzt erstellen"
                GlobalLanguage.ITALIAN -> "Crea account ora"
                GlobalLanguage.PORTUGUESE -> "Criar conta agora"
                GlobalLanguage.TURKISH -> "Hesabı Oluştur"
                GlobalLanguage.INDONESIAN -> "Buat Akun Sekarang"
                GlobalLanguage.RUSSIAN -> "Создать аккаунт"
                GlobalLanguage.CHINESE -> "立即创建账号"
                GlobalLanguage.HINDI -> "अभी खाता बनाएँ"
                else -> "Create Account"
            },
            orContinueWith = "Or continue directly with",
            continueWithGoogleButton = "Continue with Google (Enabled)",
            alreadyHaveAccountButton = "Already have an account? Sign In",
            backButtonDesc = "Back to welcome screen",
            emptyNameError = "Please enter your full name (at least 2 characters).",
            invalidEmailError = "Please enter a valid email address.",
            shortPasswordError = "Password must be at least 6 characters long.",
            passwordMismatchError = "Passwords do not match.",
            providerDisabledHint = "Email/Password sign-up is not enabled in Firebase Console yet. Continue with the enabled Google provider below."
        )
    }
}
