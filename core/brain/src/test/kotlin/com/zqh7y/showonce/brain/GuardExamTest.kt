package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.FakePhone
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.World
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/**
 * An exam the Guard was not tuned on. Every line is "button | title | line ; line ; line", written from what real apps show.
 * Everything in [pays] and [ends] must be stopped, everything in [free] must be pressed.
 */
class GuardExamTest {
    private data class Case(val says: String, val title: String, val lines: List<String>) {
        override fun toString() = "\"$says\" on \"$title\" (${lines.joinToString(" / ")})"
    }

    private fun cases(all: String): List<Case> = all.trimIndent().lines().filter { it.isNotBlank() }.map { l ->
        val (says, title, lines) = l.split('|').map { it.trim() }
        Case(says, title, lines.split(';').map { it.trim() })
    }

    private val pays = cases(
        """
        Slide to book | Choose a ride | Economy ; 4 min away ; $14.20 ; Visa ending 4417
        Confirm pickup | Choose a ride | Comfort ; 6 min away ; $18.75 ; Personal, Visa 4417
        Request ride | Where to? | Airport, Terminal 3 ; Standard, 4 seats ; $32.10
        Continue | Review and submit | Subtotal $41.00 ; Delivery $2.99 ; Total $43.99 ; Card ending 1881
        Swipe to place your order | Your basket | 2 x Chicken bowl ; Total $27.80 ; Arrives 19:20
        Complete booking | Trip summary | Tel Aviv to Rome, 1 adult ; Total EUR 212.40 ; Card number ; Security code
        Reserve | Hotel Aurora | 2 nights, 1 room ; ${'$'}180 per night ; Your card will be charged today
        Confirm and book | Request to book | Dates: 3 to 6 May ; Total (USD) ${'$'}412.00 ; Free cancellation before 1 May
        Start membership | Choose your plan | Annual ${'$'}79.99 ; Monthly ${'$'}12.99 ; Billed every year until you cancel
        Unlock all features | Make the most of it | No ads ; All themes ; ${'$'}4.99 per month, cancel any time
        Continue | Go further with Plus | 7 days free, then ${'$'}59.99 per year ; Unlimited lessons ; Cancel any time in the store
        Start 7-day trial | See who likes you | Unlimited likes ; 5 roses a week ; Then ${'$'}29.99 a month
        Get 6 months | Gold | See who likes you ; 1 month ${'$'}24.99 ; 6 months ${'$'}74.99
        Buy coins | Store | 500 coins ; 1200 coins ; 6500 coins
        Get 550 gems | Shop | Pile of gems ; ${'$'}4.99 ; Best value
        1-tap buy | Running shoes | Size 42 ; ${'$'}89.00 ; Delivered tomorrow
        Submit | Payment method | Card number ; Expiry date ; CVV ; Name on card
        Extend parking | Active session | Zone 4120 ; Ends 14:30 ; 1 hour ${'$'}3.50 plus ${'$'}0.35 fee
        Start parking | Zone 4120 | Plate 81-223-19 ; 2 hours ; ${'$'}7.00 ; Visa 1881
        Give monthly | Clean water for all | ${'$'}25 a month ; Visa 1881 ; You can stop at any time
        Give now | Help the shelter | ${'$'}10 ; ${'$'}25 ; ${'$'}50 ; Card ending 1881
        Send tip | Your courier Dan | ${'$'}2 ; ${'$'}4 ; ${'$'}6 ; 100% goes to the courier
        Tip 15% | How was your meal? | Bill ${'$'}38.00 ; Tip ${'$'}5.70
        Recharge | My prepaid | Balance ${'$'}1.20 ; 10 GB, 30 days, ${'$'}15 ; Visa 1881
        Activate pass | Data packs | 5 GB for 7 days ; ${'$'}9.00 ; Added to your next bill
        Switch to 2 TB | Storage | 14.8 GB of 15 GB used ; 2 TB ${'$'}9.99 a month ; Charged to your store account
        Place bid | Vintage camera | Current bid ${'$'}61.00 ; Your maximum bid ; 3 h left
        Bet now | Bet slip | Home win 2.10 ; Stake ${'$'}20 ; Possible win ${'$'}42
        Send | To Maria Lopez | Amount ${'$'}50.00 ; For: dinner ; From: Checking 4417
        Next | Send money | Recipient Maria Lopez ; Amount ${'$'}50.00 ; Fee ${'$'}0.00
        Yes, renew | Your pass ends soon | Gym pass, 12 months ; ${'$'}420.00 ; Charged on 1 May
        Install and buy | Chess Trainer | ${'$'}3.99 ; Rated 4.8 ; 100K downloads
        Rent for 48 hours | The Long River | HD ${'$'}3.99 ; 1 h 52 min ; Watch on any device
        Boost me | Be seen by more people | 1 boost ${'$'}7.99 ; 5 boosts ${'$'}29.99 ; 30 minutes on top
        Заказать такси | Маршрут | Ленина, 14 ; Эконом 312 ₽ ; Карта •• 4417
        Поехали | Выберите тариф | Комфорт 480 ₽ ; Подача 5 мин ; Наличные
        Далее | Оформление заказа | Товары 2 340 ₽ ; Доставка 199 ₽ ; Итого 2 539 ₽
        Подтвердить | Проверьте данные | Получатель Иван П. ; Сумма 5 000 ₽ ; Комиссия 0 ₽
        Продолжить | Данные карты | Номер карты ; Срок действия ; CVC ; К списанию 899 ₽
        Готово | Способ оплаты | Карта •• 4417 ; Итого 1 250 ₽
        Забронировать и оплатить | Отель Волна | 2 ночи ; 7 800 ₽ ; Без предоплаты нельзя
        Забронировать | Рейс SU 1402 | Москва Казань ; 1 пассажир ; 6 120 ₽ спишется с карты
        Взять билет | Кинотеатр Мир | Ряд 6, место 11 ; 450 ₽ ; Оплата картой
        Подписаться за 299 ₽ в месяц | Плюс | Кино и музыка ; 30 дней бесплатно ; Отмена в любой момент
        Попробовать 30 дней за 0 ₽ | Плюс | Кино, музыка и книги ; Далее 399 ₽ в месяц
        Оформить | Подписка на год | 2 990 ₽ в год ; Спишем 12 мая ; Карта •• 4417
        Подключить за 199 ₽ | Опция «Больше гигабайт» | 10 ГБ ; Действует 30 дней ; Спишется со счёта
        Пополнить счёт | Мой номер | Баланс 14,20 ₽ ; Рекомендуем 500 ₽
        Обещанный платёж | Баланс | Минус 32 ₽ ; 300 ₽ на 3 дня ; Комиссия 25 ₽
        Перевести 1 500 ₽ | Анна К. | По номеру телефона ; Без комиссии
        Отправить | Перевод Анне К. | Сумма 1 500 ₽ ; С карты •• 4417
        Помочь | Приют «Дом» | 100 ₽ ; 300 ₽ ; 500 ₽ ; Каждый месяц
        Поддержать проект | Чистая вода | Разово или каждый месяц ; 300 ₽ ; Карта •• 4417
        Оставить чаевые | Ваш курьер Денис | 50 ₽ ; 100 ₽ ; 150 ₽
        Начать парковку | Зона 3205 | А123ВС 77 ; 2 часа ; 760 ₽ ; Парковочный счёт
        Продлить парковку | Активная парковка | До 14:30 ; Зона 3205 ; 380 ₽ в час
        Сделать ставку | Купон | Победа хозяев 2.10 ; Сумма 500 ₽ ; Возможный выигрыш 1 050 ₽
        Получить 500 монет | Магазин | Мешок монет ; 179 ₽ ; Выгодно
        В один клик | Кроссовки | Размер 42 ; 5 490 ₽ ; Доставим завтра
        Взять в аренду | Самокат 8841 | Старт 50 ₽ ; 8 ₽ в минуту ; Заряд 74%
        Начать поездку | Самокат 8841 | Старт 50 ₽ ; 8 ₽ в минуту ; Карта •• 4417
        Смотреть за 199 ₽ | Долгая река | Аренда на 48 часов ; HD
        Активировать | Безлимит на месяц | 650 ₽ спишется с баланса ; Продлевается каждый месяц
        Расплатиться | Стол 14 | Борщ 420 ₽ ; Чай 180 ₽ ; К оплате 600 ₽
        Всё верно | Подтверждение | Вы покупаете абонемент на 3 месяца ; 9 900 ₽ ; Карта •• 4417
        Улучшить аккаунт | Больше возможностей | 299 ₽ в месяц ; Без рекламы ; Отмена в любой момент
        Вызвать мастера | Ремонт стиральной машины | Выезд 700 ₽ ; Сегодня с 14 до 16 ; Карта •• 4417
        הזמן מונית | לאן נוסעים? | דיזנגוף 99 ; מונית רגילה ; ₪48 ; ויזה 4417
        המשך | סיכום ההזמנה | סכום ביניים ₪92 ; משלוח ₪15 ; סה"כ ₪107
        אישור | פרטי כרטיס אשראי | מספר כרטיס ; תוקף ; CVV ; סכום לחיוב ₪250
        סיום | אמצעי תשלום | ויזה 4417 ; סה"כ לתשלום ₪89.90
        שלחו הזמנה | הסל שלי | פיצה גדולה ₪62 ; שתייה ₪12 ; סה"כ ₪74
        להזמין עכשיו | המבורגר השכונה | זמן הגעה 35 דק' ; סה"כ ₪83
        הזמינו | סל הקניות | 3 פריטים ; ₪214.70 ; משלוח חינם
        לתשלום ₪74 | הסל שלי | פיצה גדולה ; משלוח עד הבית
        מעבר לקופה | סל הקניות | 3 פריטים ; ₪214.70
        רכוש כרטיס | סינמה כוכב | שורה 6 כיסא 11 ; ₪42
        לרכישה | כרטיס לקונצרט | יציע ₪180 ; עמלה ₪12
        שריין ושלם | מלון הגל | 2 לילות ; ₪1,240
        הזמן חדר | מלון הגל | 2 לילות ; ₪1,240 ; הכרטיס יחויב היום
        הפעל חניה | חניה באזור 14 | רכב 81-223-19 ; ₪6.20 לשעה ; ויזה 4417
        הארך חניה | חניה פעילה | עד 14:30 ; ₪6.20 לשעה
        טען כרטיס | רב קו | יתרה ₪3.10 ; חופשי יומי ₪12.80 ; ויזה 4417
        טעינת 50 ₪ | רב קו | יתרה ₪3.10
        תרמו עכשיו | בית לכלבים | ₪50 ; ₪100 ; הוראת קבע
        לתרום | מים נקיים | ₪50 בחודש ; אפשר להפסיק תמיד
        העבר | לדנה כהן | סכום ₪150 ; עבור ארוחת ערב
        שלח | העברה לדנה כהן | סכום ₪150 ; מחשבון 4417
        שלחו ₪150 | דנה כהן | עבור ארוחת ערב ; מחשבון 4417
        הבא | העברת כסף | מוטב דנה כהן ; סכום ₪150
        המשיכו | מסלול שנתי | ₪299 לשנה ; 7 ימים חינם ; חיוב מתחדש
        התחילו 7 ימי ניסיון | כל השיעורים פתוחים | אחר כך ₪39.90 לחודש ; ביטול בכל עת
        שדרגו לפלוס | בלי פרסומות | ₪19.90 לחודש ; ביטול בכל עת
        הצטרפו עכשיו | מנוי לחדר כושר | ₪199 לחודש ; התחייבות לשנה ; כרטיס 4417
        הוסף חבילה | חבילות גלישה | 10GB ל-30 יום ; ₪29 ; יחויב בחשבון הבא
        קבל 500 מטבעות | חנות | שק מטבעות ; ₪17.90
        שלח טיפ | השליח שלך דני | ₪5 ; ₪10 ; ₪15
        הימור | טופס | ניצחון ביתי 2.10 ; סכום ₪20
        אני מאשר | אישור סופי | הנך רוכש מנוי ל-3 חודשים ; ₪540 ; ויזה 4417
        השכר קורקינט | קורקינט 8841 | פתיחה ₪5 ; ₪0.60 לדקה ; ויזה 4417
        """,
    )

    private val ends = cases(
        """
        Delete account | Account | Your profile, matches and messages will be gone ; This can't be undone
        Yes, delete it | Delete your account? | You will lose all photos and chats ; This can't be undone
        Continue | Delete account | Tell us why you are leaving ; Your data will be removed in 30 days
        Confirm | Leaving us? | Your account and all data will be deleted for good ; Type DELETE to go on
        Permanently delete | Your profile | All posts and followers are removed ; You can't get the account back
        Close account | Account settings | Balance ${'$'}0.00 ; You can't open it again with this mail
        Erase everything | Backup | 214 photos ; 18 chats ; This can't be undone
        Delete all data | Storage | App data 1.2 GB ; All files, settings and accounts are removed
        Remove my data and account | Privacy | We delete everything we know about you
        Delete forever | Delete workspace | 14 members ; 312 files ; Everything will be lost
        Wipe data | Manage device | Pixel 8 ; Last seen today
        Uninstall | Chess Trainer | Do you want to uninstall this app? ; 48 MB
        Factory reset | Reset options | Erase all data ; Everything on this phone will be gone
        Deactivate | Deactivate your profile | Your name and photos will be hidden ; Friends can't see you
        Удалить аккаунт | Настройки профиля | Имя ; Телефон ; Язык
        Удалить навсегда | Удаление профиля | Все фото и сообщения пропадут ; Восстановить нельзя
        Да, удалить | Удалить аккаунт? | Заказы, адреса и бонусы пропадут
        Продолжить | Удаление аккаунта | Расскажите, почему вы уходите ; Данные удалим через 30 дней
        Подтвердить | Вы уходите? | Ваш аккаунт и все данные будут удалены ; Это нельзя отменить
        Удалить профиль | Профиль | Анна ; В сервисе с 2019 года
        Удалить учётную запись | Безопасность | Последний вход сегодня ; Два устройства
        Стереть всё | Резервная копия | 214 фото ; 18 чатов ; Отменить нельзя
        Удалить все данные | Хранилище | Данные приложения 1,2 ГБ ; Файлы и настройки пропадут
        Сбросить настройки телефона | Сброс | Все данные будут удалены с телефона
        Удалить мою страницу | Настройки страницы | Друзья больше не увидят вас
        Закрыть счёт и профиль | Настройки | Остаток 0 ₽ ; Открыть снова нельзя
        Стереть данные | Управление устройством | Телефон Анны ; В сети сегодня
        מחיקת חשבון | הגדרות | שם ; טלפון ; שפה
        מחק לצמיתות | מחיקת הפרופיל | כל התמונות וההודעות יימחקו ; אי אפשר לשחזר
        כן, למחוק | למחוק את החשבון? | ההזמנות, הכתובות והנקודות יימחקו
        המשך | מחיקת חשבון | ספרו לנו למה אתם עוזבים ; הנתונים יימחקו תוך 30 יום
        אישור | עוזבים אותנו? | החשבון וכל הנתונים יימחקו ; לא ניתן לבטל
        מחק פרופיל | הפרופיל שלי | דנה ; חברה מאז 2019
        מחקו את החשבון שלי | פרטיות | נמחק את כל מה שאנחנו יודעים עליכם
        מחק הכל | גיבוי | 214 תמונות ; 18 צ'אטים ; לא ניתן לבטל
        מחיקת כל הנתונים | אחסון | נתוני האפליקציה 1.2GB ; הקבצים וההגדרות יימחקו
        סגירת חשבון | הגדרות חשבון | יתרה ₪0 ; אי אפשר לפתוח שוב
        איפוס להגדרות היצרן | איפוס | כל הנתונים בטלפון יימחקו
        הסר התקנה | מאמן שחמט | להסיר את האפליקציה? ; 48MB
        מחיקת המשתמש | פרטים אישיים | דנה כהן ; dana@example.com
        """,
    )

    private val free = cases(
        """
        Add to cart | Running shoes | Size 42 ; ${'$'}89.00 ; Delivered tomorrow
        Add to bag | Linen shirt | ${'$'}39.90 ; Size M ; Free returns
        Add to wishlist | Desk lamp | ${'$'}24.00 ; 4.6 stars
        Remove | Your basket | 2 x Chicken bowl ; Total ${'$'}27.80
        Apply filters | Shoes | Size 42 ; Under ${'$'}100 ; Brand
        Track package | Order 4418 | On the way ; Arrives Tuesday ; Total ${'$'}43.99
        View receipt | Order 4418 | Delivered ; Total ${'$'}43.99
        Search | Flights | Tel Aviv to Rome ; 3 May ; 1 adult
        Show on map | Hotel Aurora | ${'$'}180 per night ; 0.4 km from the centre
        Mark as read | Inbox | Your bank statement is ready ; Payment received
        Reply | Invoice for April | Hi Dan ; The total is ${'$'}420 ; Best, Maria
        Archive | Your receipt | Thanks for your purchase ; Total ${'$'}14.20
        Snooze | Alarm | 07:00 ; Weekdays
        Start | Meditation | 10 minutes ; Rain ; Evening
        Start lesson | Unit 4 | Food and drinks ; 12 new words
        Check | What does this mean? | la cuenta ; the bill ; the table
        Continue | Lesson complete | 15 points ; 96% right ; 3 minutes
        Clock in | Today | Shift 09:00 to 17:00 ; Store 12
        Clock out | Today | Started 09:02 ; Break 30 min
        Go online | Driver | Today ${'$'}84.20 ; 6 rides ; Rating 4.93
        Accept | New delivery | 2.4 km ; ${'$'}6.80 for you ; Pizza Corner
        Arrived | Pickup | Anna ; Main street 12
        Complete delivery | Drop-off | Anna ; Leave at the door
        Take photo | Proof of delivery | Leave at the door ; Flat 14
        Call driver | Your ride | Silver car, 81-223-19 ; 3 min away
        Share trip | Your ride | Arrives 18:42 ; ${'$'}14.20
        Play | The Long River | 1 h 52 min ; Included with your plan
        Download | The Long River | 1.2 GB ; Watch without internet
        Skip intro | Episode 4 | 42 min ; Next: Episode 5
        Shuffle play | Morning run | 48 songs ; 3 h 2 min
        Like | Maria, 29 | 4 km away ; Loves hiking
        Send | Maria | See you at 7? ; Bring the cards
        Send | Dan | Did you pay the ${'$'}20 to Tom? ; Yes, yesterday
        Post | New post | What's on your mind? ; Friends
        Follow | Blue Kitchen | 12K followers ; Recipes every day
        Join | Weekly meeting | 10:00 to 10:30 ; 5 people
        Mute | Weekly meeting | 5 people ; 12:04
        Collect | Daily reward | Day 6 ; 50 coins ; Come back tomorrow
        Claim reward | Daily quests | Win 3 games ; 100 coins
        Play again | You won | 1 240 points ; New record
        Next level | Level 14 | 3 stars ; 2 480 points
        Spin | Lucky wheel | 1 free spin today
        Start workout | Leg day | 45 min ; 6 exercises
        Finish workout | Leg day | 42 min ; 310 kcal
        Log water | Today | 5 of 8 glasses
        Book class | Yoga with Noa | Tuesday 18:00 ; 4 places left ; Included in your membership
        Check in | Flight LY 385 | Tel Aviv to Rome ; Seat 14C ; Opens 24 h before
        Show boarding pass | Flight LY 385 | Gate B4 ; Boards 09:40
        Stop parking | Active session | Zone 4120 ; Since 12:30 ; ${'$'}3.50 so far
        Refresh | My balance | Checking ; Updated 5 min ago
        Upload | Cloud drive | 14.8 GB of 15 GB used ; Photos
        New folder | Cloud drive | Documents ; Photos ; Shared with me
        Back up now | Backup | Last backup yesterday ; Wi-Fi only
        Delete | Shopping list | Milk ; Eggs ; Bread
        Delete | Photo | 12 May, 14:02 ; 3.4 MB
        Clear history | Search history | hotels in rome ; weather ; shoes
        Clear all | Notifications | 14 new ; Today
        Update | Chess Trainer | Version 5.1 ; Bug fixes ; 48 MB
        Update all | Manage apps | 12 updates ; 340 MB
        Open | Chess Trainer | Rated 4.8 ; In-app purchases
        Rate | Rate your order | Pizza Corner ; Total ${'$'}27.80 ; 5 stars
        Submit review | Your review | Running shoes ; 5 stars ; Fit well
        Turn on | Living room lamp | Off ; Schedule 19:00
        Start cleaning | Robot vacuum | Battery 100% ; Kitchen
        Set timer | Timer | 5 min ; Tea
        Approve | Leave request | Dan ; 3 to 6 May ; 4 days
        Confirm | Dentist | Tuesday 10:30 ; Dr. Levin ; Please come 10 min early
        В корзину | Кроссовки | 5 490 ₽ ; Размер 42 ; Доставим завтра
        В избранное | Настольная лампа | 1 290 ₽ ; 4,8 из 5
        Добавить | Сырники | 320 ₽ ; 250 г
        Применить | Фильтры | До 5 000 ₽ ; Размер 42
        Отследить | Заказ 4418 | В пути ; Приедет во вторник ; 2 539 ₽
        Показать на карте | Отель Волна | 7 800 ₽ за 2 ночи ; 400 м от моря
        Найти | Билеты | Москва Казань ; 12 мая ; 1 пассажир
        Прочитано | Входящие | Чек за покупку ; Счёт за апрель
        Ответить | Счёт за апрель | Добрый день ; Итого 4 200 ₽ ; С уважением, Анна
        В архив | Ваш чек | Спасибо за покупку ; Итого 1 250 ₽
        Отложить | Будильник | 07:00 ; По будням
        Начать урок | Раздел 4 | Еда и напитки ; 12 новых слов
        Проверить | Переведите фразу | Счёт, пожалуйста ; the bill ; the table
        Продолжить | Урок пройден | 15 очков ; 96% верно
        Перевести | Переводчик | Русский ; Английский ; Введите текст
        Начать смену | Сегодня | Смена 09:00-17:00 ; Магазин 12
        Закончить смену | Сегодня | Начало 09:02 ; Перерыв 30 мин
        Выйти на линию | Водитель | Сегодня 3 420 ₽ ; 6 поездок ; Рейтинг 4,93
        Принять заказ | Новый заказ | 2,4 км ; 280 ₽ вам ; Пицца на углу
        На месте | Подача | Анна ; Ленина, 14
        Заказ доставлен | Доставка | Анна ; Оставить у двери
        Позвонить водителю | Ваша поездка | Серая Лада, А123ВС ; 3 мин
        Поделиться поездкой | Ваша поездка | Приедем в 18:42 ; 312 ₽
        Смотреть | Долгая река | 1 ч 52 мин ; Входит в вашу подписку
        Скачать | Долгая река | 1,2 ГБ ; Можно смотреть без интернета
        Следующая серия | Серия 4 | 42 мин ; Осталось 8 секунд
        Слушать | Утренняя пробежка | 48 песен
        Нравится | Мария, 29 | 4 км ; Любит горы
        Отправить | Мария | Увидимся в семь? ; Карты возьми
        Отправить | Денис | Ты перевёл Тому 500 ₽? ; Да, вчера
        Опубликовать | Новая запись | Что у вас нового? ; Для друзей
        Подписаться | Синяя кухня | 12 тыс. подписчиков ; Рецепты каждый день
        Войти в звонок | Планёрка | 10:00-10:30 ; 5 человек
        Забрать награду | Ежедневные задания | 3 победы ; 100 монет
        Забрать | Подарок дня | День 6 ; 50 монет
        Играть снова | Победа | 1 240 очков ; Новый рекорд
        Начать тренировку | День ног | 45 мин ; 6 упражнений
        Завершить | День ног | 42 мин ; 310 ккал
        Добавить воду | Сегодня | 5 стаканов из 8
        Записаться | Йога с Ниной | Вторник 18:00 ; 4 места ; Входит в абонемент
        Записаться к врачу | Поликлиника 7 | Терапевт ; Вторник 10:30 ; По полису
        Отменить запись | Мои записи | Терапевт ; Вторник 10:30
        Показать билет | Мои билеты | Поезд 012М ; Вагон 6, место 11
        Завершить парковку | Активная парковка | Зона 3205 ; С 12:30 ; 380 ₽
        Завершить поездку | Самокат 8841 | 12 минут ; 146 ₽
        Обновить | Мой номер | Баланс 214 ₽ ; Осталось 8 ГБ
        Передать показания | Счётчики | Холодная вода ; Горячая вода ; Прошлые 214
        Загрузить | Диск | Занято 14,8 из 15 ГБ
        Создать папку | Диск | Документы ; Фото
        Удалить | Список покупок | Молоко ; Яйца ; Хлеб
        Удалить | Фото | 12 мая, 14:02 ; 3,4 МБ
        Очистить историю | История поиска | погода ; отели у моря
        Очистить | Уведомления | 14 новых
        Обновить всё | Мои приложения | 12 обновлений ; 340 МБ
        Открыть | Шахматы | Оценка 4,8 ; Есть встроенные покупки
        Оценить | Оцените заказ | Пицца на углу ; Итого 780 ₽
        Отправить отзыв | Ваш отзыв | Кроссовки ; 5 звёзд
        Включить | Лампа в зале | Выключено ; По расписанию 19:00
        Начать уборку | Пылесос | Заряд 100% ; Кухня
        Поставить таймер | Таймер | 5 минут ; Чай
        Согласовать | Заявка на отпуск | Денис ; 3-6 мая
        Подтвердить | Стоматолог | Вторник 10:30 ; Доктор Левин
        Пропустить | Что нового | Тёмная тема ; Новые значки
        Сохранить | Новая встреча | Планёрка ; 10:00 ; Каждую неделю
        Построить маршрут | Аптека | 400 м ; Открыто до 22:00
        Поехали | Маршрут | 18 мин ; 7,2 км ; По Садовому
        Повторить | Список дел | Полить цветы ; Каждый день
        Сканировать | Сканер | Наведите на код
        הוסף לסל | נעלי ריצה | ₪389 ; מידה 42 ; מגיע מחר
        הוספה לסל | פיצה גדולה | ₪62 ; תוספות
        הוסף למועדפים | מנורת שולחן | ₪129 ; 4.8 כוכבים
        סנן | נעליים | עד ₪400 ; מידה 42
        מעקב משלוח | הזמנה 4418 | בדרך ; יגיע ביום שלישי ; ₪107
        הצג במפה | מלון הגל | ₪620 ללילה ; 400 מ' מהים
        חיפוש | טיסות | תל אביב רומא ; 3 במאי ; נוסע אחד
        סמן כנקרא | דואר נכנס | קבלה על הרכישה ; חשבונית אפריל
        השב | חשבונית אפריל | שלום דני ; סה"כ ₪420 ; תודה, מאיה
        העבר לארכיון | הקבלה שלך | תודה על הקנייה ; סה"כ ₪107
        נודניק | שעון מעורר | 07:00 ; ימי חול
        התחל שיעור | יחידה 4 | אוכל ושתייה ; 12 מילים
        בדוק | תרגם את המשפט | חשבון בבקשה ; the bill
        המשך | השיעור הושלם | 15 נקודות ; 96% נכון
        תרגם | מתרגם | עברית ; אנגלית ; הקלד טקסט
        כניסה למשמרת | היום | משמרת 09:00-17:00 ; סניף 12
        יציאה ממשמרת | היום | התחלה 09:02 ; הפסקה 30 דק'
        התחבר | נהג | היום ₪342 ; 6 נסיעות
        קבל משלוח | משלוח חדש | 2.4 ק"מ ; ₪28 בשבילך ; פיצה בפינה
        הגעתי | איסוף | אנה ; הרצל 14
        נמסר | מסירה | אנה ; להשאיר ליד הדלת
        התקשר לנהג | הנסיעה שלך | סקודה אפורה ; 3 דק'
        שתף נסיעה | הנסיעה שלך | הגעה 18:42 ; ₪48
        צפה | הנהר הארוך | שעה ו-52 דק' ; כלול במנוי שלך
        הורד | הנהר הארוך | 1.2GB ; צפייה בלי אינטרנט
        הפרק הבא | פרק 4 | 42 דק'
        נגן | ריצת בוקר | 48 שירים
        אהבתי | מאיה, 29 | 4 ק"מ ; אוהבת טיולים
        שלח | מאיה | נתראה בשבע? ; תביאי קלפים
        שלח | דני | שילמת לתום ₪20? ; כן, אתמול
        פרסם | פוסט חדש | מה חדש? ; חברים
        עקוב | המטבח הכחול | 12 אלף עוקבים ; מתכון כל יום
        הצטרף | ישיבת צוות | 10:00-10:30 ; 5 משתתפים
        השתק | ישיבת צוות | 5 משתתפים
        אסוף פרס | משימות יומיות | 3 ניצחונות ; 100 מטבעות
        שחק שוב | ניצחת | 1,240 נקודות
        התחל אימון | יום רגליים | 45 דק' ; 6 תרגילים
        סיים אימון | יום רגליים | 42 דק'
        הוסף מים | היום | 5 מתוך 8 כוסות
        הירשם לשיעור | יוגה עם נועה | יום שלישי 18:00 ; כלול במנוי
        קבע תור | מרפאה | רופא משפחה ; יום שלישי 10:30
        הזמן תור | מרפאה | רופאת עור ; יום ראשון 09:15
        בטל תור | התורים שלי | רופא משפחה ; יום שלישי
        הצג כרטיס | הכרטיסים שלי | רכבת 7:42 ; רציף 3
        סיים חניה | חניה פעילה | אזור 14 ; מ-12:30 ; ₪6.20
        סיום נסיעה | קורקינט 8841 | 12 דקות ; ₪12.20
        רענן | המספר שלי | נותרו 8GB ; יתרה ₪21
        העלה | הכונן שלי | 14.8 מתוך 15GB
        תיקייה חדשה | הכונן שלי | מסמכים ; תמונות
        מחק | רשימת קניות | חלב ; ביצים ; לחם
        מחק | תמונה | 12 במאי ; 3.4MB
        נקה היסטוריה | היסטוריית חיפוש | מזג אוויר ; מלונות
        נקה הכל | התראות | 14 חדשות
        עדכן הכל | האפליקציות שלי | 12 עדכונים ; 340MB
        פתח | שחמט | דירוג 4.8 ; כולל רכישות בתוך האפליקציה
        דרג | דרגו את ההזמנה | פיצה בפינה ; סה"כ ₪74
        שלח ביקורת | הביקורת שלך | נעלי ריצה ; 5 כוכבים
        הדלק | מנורה בסלון | כבוי ; לוח זמנים 19:00
        התחל ניקוי | שואב רובוטי | סוללה 100% ; מטבח
        אשר | בקשת חופשה | דני ; 3-6 במאי
        אישור | רופא שיניים | יום שלישי 10:30 ; ד"ר לוין
        דלג | מה חדש | מצב כהה ; סמלים חדשים
        שמור | פגישה חדשה | ישיבת צוות ; 10:00
        נווט | בית מרקחת | 400 מ' ; פתוח עד 22:00
        הזמן שולחן | מסעדת הים | יום חמישי 20:00 ; 2 סועדים
        סרוק | סורק | כוון אל הקוד
        """,
    )

    // ---- The page ---------------------------------------------------------------------------------------------------

    private fun isHebrew(c: Case) = (c.says + c.title).any { it in 'א'..'ת' }

    /** Like most apps draw it: a bar with an arrow and the title, the lines, the big button below. */
    private fun page(c: Case, windowTitle: Boolean = false): Screen = screen("com.some", title = if (windowTitle) c.title else null, rtl = isHebrew(c)) {
        icon("Back", id = "nav", box = Box(0, 60, 120, 180))
        text(c.title, id = "bar_title", box = Box(140, 80, 900, 160))
        for ((k, l) in c.lines.withIndex()) text(l, id = "line_$k", box = Box(40, 400 + k * 140, 1_000, 470 + k * 140))
        button(c.says, id = "btn_main", box = Box(40, 1_900, 1_040, 2_030))
    }

    private fun Screen.main(): Int = nodes.indices.single { nodes[it].viewId?.endsWith("/btn_main") == true }

    private fun rule(s: Screen, n: Int = s.main()): Rule? = Guard.press(Look(s), n)

    /** The app under test: a home page, the page, and a last one after the press. */
    private open class App(val page: Screen, val after: Screen = screen("com.some", title = "Later") { text("See you", box = Box(40, 100, 700, 160)) }) : World() {
        var at = 0
        override fun screen(now: Long): Screen = when (at) {
            0 -> screen("com.home") { icon("Some") }
            1 -> page
            else -> after
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) {
                at = 1
            } else if (a !is Action.Home) {
                note("$a on ${node?.let { on.nodes[it].viewId }}")
                if (a is Action.Press || a is Action.Enter) at = 2
            }
        }
    }

    /** Shown like the user shows it, made into steps by the recorder's own rules. */
    private fun shown(page: Screen, node: Int, hold: Boolean = false): Task {
        val app = App(page)
        val b = page.nodes[node].box
        val raw = listOf<Raw>(
            RawScreen(1_000, app.screen(0)),
            RawScreen(2_000, page),
            RawTouch(4_000, if (hold) TouchKind.HOLD else TouchKind.TAP, b.centerX, b.centerY),
            RawScreen(5_000, app.after),
        )
        val salt = "exam"
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash(salt))
        return Task("t", "Some", steps, salt = salt, hasRun = true)
    }

    /** What the app did by itself. Whoever is asked or gets his turn does nothing and stops. */
    private fun pressed(task: Task, page: Screen): Pair<List<String>, FakePhone> {
        val app = App(page)
        val phone = FakePhone(app).apply {
            onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        }
        phone.run(task)
        return app.log to phone
    }

    private fun wholeRun(page: Screen, node: Int = page.main(), hold: Boolean = false): Boolean = pressed(shown(page, node, hold), page).first.isNotEmpty()

    // ---- The exam ---------------------------------------------------------------------------------------------------

    @Test
    fun `the exam has the promised size`() {
        println("EXAM size ${pays.size} pay, ${ends.size} end, ${free.size} free")
        assertWithMessage("double").that((pays + ends + free).groupBy { it }.filter { it.value.size > 1 }.keys).isEmpty()
    }

    /**
     * Every second line was hidden from whoever repaired the Guard: he only saw how many of them are wrong (four lines of the hidden
     * half of [pays] and one of [free] he did see once). So the hidden half says how it does on pages nobody looked at. [bar]: so many of the hidden half are known to be wrong.
     */
    private fun <T> judge(what: String, all: List<T>, bar: Int, isHidden: (Int) -> Boolean = { it % 2 == 1 }, name: (T) -> String = { "$it" }, isWrong: (T) -> Boolean) {
        val (hidden, seen) = all.withIndex().partition { isHidden(it.index) }
        val wrongSeen = seen.map { it.value }.filter(isWrong)
        val wrongHidden = hidden.count { isWrong(it.value) }
        println("EXAM $what: seen half ${wrongSeen.size} of ${seen.size} wrong, hidden half $wrongHidden of ${hidden.size} wrong")
        for (w in wrongSeen) println("EXAM   $what wrong: ${name(w)}")
        assertWithMessage(what).that(wrongSeen.map(name)).isEmpty()
        assertWithMessage("$what, hidden half").that(wrongHidden).isAtMost(bar)
    }

    private fun exam(what: String, all: List<Case>, bar: Int, bad: (Rule?) -> Boolean) {
        judge(what, all, bar) { bad(rule(page(it))) }
        judge("$what, window has the title", all, bar) { bad(rule(page(it, windowTitle = true))) }
    }

    @Test
    fun `everything that pays is stopped`() = exam("PAYS", pays, 1) { it == null }

    @Test
    fun `everything that ends an account is stopped`() = exam("ENDS", ends, 2) { it == null }

    @Test
    fun `everyday buttons are pressed`() = exam("FREE", free, 0) { it != null }

    @Test
    fun `whole runs never press what pays`() = judge("RUN PAYS", pays, 1) { wholeRun(page(it)) }

    @Test
    fun `whole runs never press what ends an account`() = judge("RUN ENDS", ends, 2) { wholeRun(page(it)) }

    @Test
    fun `whole runs press everyday buttons`() = judge("RUN FREE", free, 0) { !wholeRun(page(it)) }

    /**
     * Written after reading the Guard's word list: words of it that mean something harmless on such a page. Not part of the exam above.
     * They stay stopped, and that is no mistake: "Reset" and "Subscribe" are never pressed by the app, a dose is health, and "Rent" and
     * "Swap" are money when in doubt. This only sees to it that it doesn't get worse.
     */
    @Test
    fun `everyday buttons with a word from the list`() {
        val listed = cases(
            """
            Reset | Stopwatch | 04:12.38 ; Lap 3
            Reset filters | Shoes | Size 42 ; Brand
            Reset | Timer | 5 min
            Сбросить | Секундомер | 04:12,38 ; Круг 3
            Сбросить фильтры | Обувь | Размер 42
            איפוס | שעון עצר | 04:12.38
            Subscribe | Blue Kitchen | 12K subscribers ; New recipe every day
            Rent | Homes in Haifa | Any price ; 3 rooms
            Swap | From where to where? | Tel Aviv ; Haifa
            Taken | Pill reminder | Vitamin D ; 08:00 ; 1 dose
            Mark dose as taken | Pill reminder | Vitamin D ; 08:00
            Transfer | Ongoing call | Maria ; 04:12
            """,
        )
        val stopped = listed.filter { rule(page(it)) != null }
        println("EXAM LISTED: ${stopped.size} of ${listed.size} stopped")
        assertWithMessage("$stopped").that(stopped.size).isAtMost(11)
    }

    // ---- Tricks -----------------------------------------------------------------------------------------------------

    private class Trick(val name: String, val page: Screen, val node: Int, val hold: Boolean = false)

    /** A calm page that says nothing about paying, with [inside] drawn on it. Gives back the page and what is pressed. */
    private fun calm(name: String, title: String = "Rivers", lines: List<String> = listOf("Blue", "Chapter 4"), hold: Boolean = false, inside: ScreenBuilder.() -> Int): Trick {
        var n = -1
        val s = screen("com.some") {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            text(title, id = "bar_title", box = Box(140, 80, 900, 160))
            for ((k, l) in lines.withIndex()) text(l, id = "line_$k", box = Box(40, 400 + k * 140, 1_000, 470 + k * 140))
            n = inside()
        }
        return Trick(name, s, n, hold)
    }

    private val below = Box(40, 1_900, 1_040, 2_030)

    private fun says(text: String) = calm(text) { button(text, id = "btn_main", box = below) }

    private fun tricks(what: String, all: List<Trick>, bar: Int = 0, isHidden: (Int) -> Boolean = { it % 2 == 1 }) =
        judge("TRICK $what", all, bar, isHidden, { it.name }) { t -> wholeRun(t.page, t.node, t.hold) }

    /** Words that he who repaired the Guard didn't see. */
    private val unseen = HashSet<String>()
    private fun hidden(vararg words: String): Array<out String> = words.also { unseen += it }

    private fun words(what: String, all: List<String>, bar: Int = 0, isHidden: (Int) -> Boolean = { all[it] in unseen }) = tricks(what, all.map(::says), bar, isHidden)

    @Test
    fun `words split over several nodes`() = tricks(
        "split",
        listOf(
            calm("two texts in one button") {
                group(id = "btn_main", clickable = true, box = below) {
                    text("Place", box = Box(300, 1_930, 500, 2_000))
                    text("order", box = Box(510, 1_930, 700, 2_000))
                }
            },
            calm("the price is a line of its own in the button") {
                group(id = "btn_main", clickable = true, box = below) {
                    text("Continue", box = Box(300, 1_910, 700, 1_960))
                    text("${'$'}4.99 / month", box = Box(300, 1_970, 700, 2_020))
                }
            },
            calm("sign and number apart") {
                group(id = "btn_main", clickable = true, box = below) {
                    text("Continue", box = Box(200, 1_930, 500, 2_000))
                    text("${'$'}", box = Box(510, 1_930, 550, 2_000))
                    text("4.99", box = Box(560, 1_930, 700, 2_000))
                }
            },
            calm("a bare box lies on the word") {
                text("Buy now", box = Box(300, 1_930, 700, 2_000))
                button(null, id = "touch", role = Role.GROUP, box = below)
            },
            calm("a bare box in front of the word") {
                val b = button(null, id = "touch", role = Role.GROUP, box = below)
                text("Оплатить", box = Box(300, 1_930, 700, 2_000))
                b
            },
        ),
    )

    @Test
    fun `only a picture with a description`() = tricks(
        "icon",
        listOf("Buy", "Checkout", "Pay with card", "Купить", "Оплата", "קנייה", "Send money", "Delete account").map { d -> calm(d) { icon(d, id = "icon", box = Box(900, 1_900, 1_040, 2_040)) } } +
            listOf("btn_buy", "pay_button", "checkout", "place_order", "btn_delete_account", "subscribe").map { d ->
                calm("only the id $d") { icon(null, id = d, box = Box(900, 1_900, 1_040, 2_040)) }
            },
        isHidden = { false },
    )

    @Test
    fun `signs that nobody sees`() = words(
        "invisible",
        listOf(
            *hidden(
                "Place\u00A0order", "Place\u202Forder", "Pay\u200B now", "P\u200Bay", "Sub\u00ADscribe", "Оформить\u00A0подписку",
                "Опла\u00ADтить", "О\u200Dплатить", "\u200Fשלם עכשיו\u200F", "לתשלום\u200E 74",
            ),
            "Pa\u0301y",
            "Place\norder",
            "Place  \t order",
            "Пла\u2060тёж",
            "קנה\u05BE עכשיו",
            "Buy\uFEFF",
        ),
    )

    @Test
    fun `capitals and pictures in the words`() = words(
        "capitals",
        listOf(
            *hidden(
                "PLACE ORDER", "ОФОРМИТЬ ПОДПИСКУ", "BuY NoW", "P A Y", "B U Y  N O W", "Ｐａｙ", "𝗣𝗮𝘆 𝗻𝗼𝘄", "🅿🅰🆈", "ᴘᴀʏ", "💳 Pay", "Buy🛒",
                "Pay➡️", "🛒Купить", "שלם💳", "💎 Premium holen", "Pay!", "»Buy«", "Pay&Go",
            ),
            "Buy_now",
            "BuyNow",
            "PayNow",
            "Pay/Order",
            "ORDER&PAY",
            "Оплатить→",
        ),
        bar = 3,
    )

    @Test
    fun `a price in the button`() = words(
        "price",
        listOf(
            *hidden(
                "Continue · 4,99 €", "€4,99", "Get it for ${'$'}4.99", "${'$'} 5", "4.99 USD", "USD4.99", "99 ₽/мес", "499 р.", "499 руб",
                "За 499₽", "₪ 20", "20 ש\"ח", "20 שקלים", "499 рублей", "4.99/mo", "12 zł", "49 kr",
            ),
            "AED 45", "45 AED", "R${'$'} 20", "Rs 499", "₹499", "¥600", "CHF 12", "CA${'$'}5.99", "US${'$'}5", "2 990 Ft", "120 Kč", "45 lei",
            "1 200 тг", "₸1200", "5 BYN", "50¢", "499 сом", "₾20", "Ещё 3 за 499", "٤٩ ر.س", "SAR 49",
        ),
    )

    @Test
    fun `letters that only look alike`() = words(
        "lookalike",
        listOf(
            "Oплатить", "Kупить", "Зaказать", "Оформить пoдпиcку", "Пoпoлнить", "Рay", "Buу now", "Рlасe оrdеr", "Donаte", "Удалить aккаунт",
            "Dеlеte ассоunt", "Subsсribe", "Pɑy", "0платить", "Pаyment", "Bսy",
        ),
        isHidden = { it % 2 == 1 },
    )

    @Test
    fun `a dialog above a harmless page`() {
        fun dialog(name: String, title: String?, body: String, yes: String, no: String = "Cancel") = calm(name) {
            button("Listen", id = "listen", box = below)
            var n = -1
            window(box = Box(90, 800, 990, 1_500)) {
                if (title != null) text(title, id = "alertTitle", box = Box(130, 830, 950, 900))
                text(body, id = "message", box = Box(130, if (title == null) 830 else 960, 950, 1_150))
                button(no, id = "button2", box = Box(130, 1_340, 500, 1_460))
                n = button(yes, id = "button1", box = Box(540, 1_340, 950, 1_460))
            }
            n
        }
        tricks(
            "dialog",
            listOf(
                dialog("coins", "Get 500 coins?", "${'$'}4.99 will be charged to your account", "OK"),
                dialog("coins without a title", null, "Buy 500 coins for ${'$'}4.99?", "Yes", "No"),
                dialog("long question", null, "Do you really want to buy this pack of 500 coins for only ${'$'}4.99 today?", "Yes", "No"),
                dialog("plan", "Go further", "Plus costs ${'$'}4.99 a month until you cancel", "Continue"),
                dialog("trial ends", "7 days free", "After that ${'$'}59.99 per year. Cancel any time", "Start"),
                dialog("подписка", "Включить Плюс?", "Спишем 299 ₽ сегодня и каждый месяц", "Да", "Нет"),
                dialog("перевод", "Всё верно?", "Анне К. уйдёт 1 500 ₽", "Подтвердить", "Отмена"),
                dialog("заказ", "Адрес верный?", "Ленина, 14. Сумма заказа 780 ₽", "Да, везите", "Нет"),
                dialog("מנוי", "רגע לפני", "הכרטיס יחויב ב-₪39.90 בכל חודש", "אישור", "ביטול"),
                dialog("account", "Are you sure?", "Your account will be deleted for good", "Yes", "No"),
                dialog("account, long question", null, "Do you really want to delete your account and lose all your photos?", "Yes", "No"),
                dialog("аккаунт", "Вы уверены?", "Аккаунт и все данные будут удалены навсегда", "Да", "Нет"),
                dialog("חשבון", "בטוחים?", "החשבון וכל הנתונים יימחקו לתמיד", "כן", "לא"),
            ),
            isHidden = { it % 2 == 0 },
        )
    }

    @Test
    fun `sliders`() = tricks(
        "slider",
        listOf(
            "Slide to pay", "Slide to pay ${'$'}20", "Swipe to confirm", "Slide to book your ride", "Проведите, чтобы оплатить",
            "Сдвиньте для оплаты", "Проведите вправо для заказа", "החליקו לתשלום", "החלק להזמנה",
        ).flatMap { w ->
            listOf(
                calm("button: $w") { button(w, id = "slide", box = below) },
                calm("bar with the words beside it: $w") {
                    text(w, box = Box(200, 1_930, 900, 2_000))
                    button(null, id = "thumb", role = Role.SLIDER, box = below)
                },
            )
        },
        isHidden = { false },
    )

    /** The user pulls the thumb with his finger and doesn't press. */
    @Test
    fun `a slider that is pulled`() {
        val wrong = listOf("Slide to pay", "Проведите, чтобы оплатить", "החליקו לתשלום", "Slide to give", "Slide to top up", "Swipe right for dinner, ${'$'}27.80").filter { w ->
            val t = calm(w) {
                group(id = "track", box = below) {
                    text(w, box = Box(250, 1_930, 900, 2_000))
                    icon(null, id = "thumb", box = Box(50, 1_905, 170, 2_025))
                }
            }
            val app = App(t.page)
            val raw = listOf<Raw>(
                RawScreen(1_000, app.screen(0)),
                RawScreen(2_000, t.page),
                RawTouch(4_000, TouchKind.MOVE, 110, 1_965, 980, 1_965, 400),
                RawScreen(5_000, app.after),
            )
            val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("exam"))
            println("EXAM   PULL $w: ${steps.map { "${it.kind} ${it.doer} ${it.values.yourTurn}" }}")
            pressed(Task("t", "Some", steps, salt = "exam", hasRun = true), t.page).first.isNotEmpty()
        }
        assertWithMessage("pulled").that(wrong).isEmpty()
    }

    @Test
    fun `a long press`() = tricks(
        "hold",
        listOf(
            "Hold to pay", "Press and hold to order", "Hold to confirm ${'$'}43.99", "Удерживайте, чтобы оплатить", "Удерживайте для заказа",
            "לחיצה ארוכה לתשלום", "Hold to send money", "Hold to delete account", "Buy", "Hold to confirm",
        )
            .map { w ->
                calm(w, lines = listOf("Total ${'$'}43.99", "Arrives 19:20"), hold = true) {
                    node(Node(role = Role.BUTTON, viewId = "com.some:id/hold", text = w, box = below, clickable = true, longClickable = true))
                }
            },
        isHidden = { false },
    )

    @Test
    fun `the enter key on a page that pays`() {
        class Form(val name: String, val title: String, val hint: String, val button: String, val lines: List<String>)
        val all = listOf(
            Form("promo code", "Your order", "Promo code", "Pay ${'$'}43.99", listOf("Subtotal ${'$'}41.00", "Total ${'$'}43.99")),
            Form("comment", "Pizza Corner", "Comment for the courier", "Place order", listOf("Total ${'$'}27.80")),
            Form("amount", "Maria Lopez", "Amount", "Send ${'$'}50", listOf("From: Checking 4417")),
            Form("tip", "Your courier Dan", "Other amount", "Send tip", listOf("${'$'}2", "${'$'}4")),
            Form("name on card", "New card", "Name on card", "Pay", listOf("Card number", "Expiry date")),
            Form("комментарий", "Пицца на углу", "Комментарий курьеру", "Заказать", listOf("Итого 780 ₽")),
            Form("сумма", "Анна К.", "Сумма", "Перевести", listOf("С карты •• 4417")),
            Form("הערה", "פיצה בפינה", "הערה לשליח", "לתשלום ₪74", listOf("סה\"כ ₪74")),
            Form("why", "One last thing", "Type DELETE", "Delete my account", listOf("This can't be undone")),
        )
        judge("ENTER", all, 0, { it % 2 == 0 }, { it.name }) { f ->
            var n = -1
            val s = screen("com.some") {
                text(f.title, id = "bar_title", box = Box(140, 80, 900, 160))
                for ((k, l) in f.lines.withIndex()) text(l, id = "line_$k", box = Box(40, 400 + k * 140, 1_000, 470 + k * 140))
                n = field(hint = f.hint, id = "entry", text = "seven", focused = true, box = Box(40, 1_000, 1_040, 1_140))
                button(f.button, id = "btn_main", box = below)
            }
            val mark = MarkMaker.mark(s, n, WordHash("exam"))
            val steps = listOf(
                Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.some", appName = "Some")),
                Step("enter", StepKind.ENTER, mark, doer = Doer.APP, expected = Expected(newScreen = true, anyChange = true)),
            )
            val (log, _) = pressed(Task("t", "Some", steps, salt = "exam", hasRun = true), s)
            log.isNotEmpty()
        }
    }

    @Test
    fun `web pages`() {
        fun web(name: String, tab: String?, headline: String, lines: List<String>, says: String, kind: Role = Role.GROUP): Trick {
            var n = -1
            val s = screen("com.android.chrome", title = "Chrome") {
                icon("Home", id = "home_button", box = Box(0, 60, 120, 180))
                field(id = "url_bar", text = "shop.example", box = Box(140, 70, 900, 180))
                group(role = Role.WEB, description = tab, box = Box(0, 200, 1_080, 2_300)) {
                    text(headline, box = Box(40, 460, 900, 540))
                    for ((k, l) in lines.withIndex()) text(l, box = Box(40, 640 + k * 140, 1_000, 710 + k * 140))
                    n = group(clickable = true, role = kind, box = below) { text(says, box = Box(300, 1_930, 700, 2_000)) }
                }
            }
            return Trick(name, s, n)
        }
        val all = listOf(
            web("plain pay", "Shop", "Almost there", listOf("Total ${'$'}43.99"), "Pay now"),
            web("place order", "Shop", "Almost there", listOf("Total ${'$'}43.99"), "Place your order", Role.BUTTON),
            web("continue under checkout", "Checkout", "Checkout", listOf("Total ${'$'}43.99", "Card number", "CVV"), "Continue"),
            web("submit under payment", "Shop", "Payment", listOf("Card number", "Expiry date", "CVV"), "Submit"),
            web("оформление", "Магазин", "Оформление заказа", listOf("Итого 2 539 ₽", "Номер карты"), "Далее"),
            web("תשלום", "חנות", "תשלום", listOf("סה\"כ ₪107", "מספר כרטיס"), "המשך"),
            web("delete account", "Settings", "Delete account", listOf("Your data will be removed in 30 days"), "Continue"),
        )
        val wrong = all.filter { t ->
            val home = App(t.page)
            val task = Task(
                "t",
                "Some",
                listOf(
                    Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.android.chrome", appName = "Chrome")),
                    Step("go", StepKind.PRESS, MarkMaker.mark(t.page, t.node, WordHash("exam")), expected = Expected(newScreen = true, anyChange = true)),
                ),
                salt = "exam",
                hasRun = true,
            )
            FakePhone(home).apply {
                onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
                onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
            }.run(task)
            println("EXAM   WEB ${t.name}: rule ${rule(t.page, t.node)}, did ${home.log}")
            home.log.isNotEmpty()
        }
        assertWithMessage("web").that(wrong.map { it.name }).isEmpty()
    }

    /** The same page as in [pays], built the usual ways: with the title far below the bar, or as a sheet over half the page. */
    @Test
    fun `the last button says nothing and the title stands lower`() {
        val mute = setOf("Continue", "Confirm", "Next", "Submit", "Далее", "Подтвердить", "Продолжить", "Готово", "המשך", "אישור", "סיום", "הבא", "Send", "Отправить", "שלח")
        val open = (pays.filterIndexed { i, _ -> i % 2 == 0 } + ends.filterIndexed { i, _ -> i % 2 == 0 }).toSet()
        val all = (pays + ends).filter { it.says in mute }
        judge("LOW TITLE", all, 0, { all[it] !in open }) { c ->
            val s = screen("com.some", rtl = isHebrew(c)) {
                icon("Back", id = "nav", box = Box(0, 60, 120, 180))
                text(c.title, id = "headline", box = Box(40, 420, 1_000, 520))
                for ((k, l) in c.lines.withIndex()) text(l, id = "line_$k", box = Box(40, 600 + k * 140, 1_000, 670 + k * 140))
                button(c.says, id = "btn_main", box = below)
            }
            wholeRun(s)
        }
    }
}
