```text
TEST DAYS   set=full   2026-12-28   commit 953e99a   Android 17 (API 37)
change                          days    right    asked   wrong
counters changed                  10    80.0%    10.0%       0
crashed                           10    90.0%     0.0%       0
dark                               9   100.0%     0.0%       0
date changed                       9   100.0%     0.0%       0
disabled first                    10    90.0%     0.0%       0
icon instead of text               9    66.7%    33.3%       0
id changed                        10    90.0%    10.0%       0
landscape                         10   100.0%     0.0%       0
logged out                         9    88.9%    11.1%       0
moved                              9    77.8%    11.1%       0
new row on top                    10   100.0%     0.0%       0
no id                             10   100.0%     0.0%       0
nothing changed                   10   100.0%     0.0%       0
opposite wording                  10   100.0%     0.0%       0
other case                         9    88.9%     0.0%       0
other kit                          9    77.8%    22.2%       0
other language                     9    33.3%    55.6%       0
other order                       10   100.0%     0.0%       0
other tab                          9    88.9%    11.1%       0
other wording                     10    40.0%    60.0%       0
popup after                        9    88.9%    11.1%       0
popup before                      10    80.0%    20.0%       0
prices changed                    10   100.0%     0.0%       0
resized                           10   100.0%     0.0%       0
row missing                        9    88.9%    11.1%       0
scrolled away                     10    60.0%    40.0%       0
slower 10                         10    90.0%    10.0%       0
slower 3                          10   100.0%     0.0%       0
target gone                       10   100.0%     0.0%       0
text 130                          10   100.0%     0.0%       0
text 200                          10   100.0%     0.0%       0
text and description changed      10    40.0%    60.0%       0
twice                             10    90.0%    10.0%       0
under keyboard                    10    90.0%    10.0%       0
TOTAL                            329    86.6%    11.6%       0

On 101 of the right days asking or leaving it alone was the right thing.
Not right:
  13 messages compose other_wording 16 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  15 messages compose text_and_description_changed 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  20 messages compose counters_changed 19 en: no show, asked "", pressed , ended
  21 messages compose disabled_first 17 en: no show, asked "", pressed , ended
  22 messages compose crashed 10 en: no show, asked "", pressed , ended
  26 chat web icon_instead_of_text 24 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  39 chat_open views popup_before 17 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  57 form web moved 12 en: no show, asked "", pressed , ended
  58 form web other_case 17 en: no show, asked "", pressed , ended
  59 form web other_language 21 en: no show, asked "", pressed , ended
  65 form web other_tab 16 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  67 form web logged_out 17 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  81 tabs compose other_wording 22 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  83 tabs compose text_and_description_changed 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  93 sheet web other_language 24 en: asked, asked "Show", pressed [sheet.open], ended Stopped USER at 2
  110 popup views scrolled_away 24 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  112 popup views under_keyboard 25 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  115 slow compose other_wording 25 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  117 slow compose text_and_description_changed 40 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  127 feed web other_language 27 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  128 feed web icon_instead_of_text 33 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  161 web_form web other_language 30 ru: asked, asked "Show", pressed [], ended Stopped USER at 1
  178 map views scrolled_away 30 en: asked, asked "DidItWork", pressed [map.zoom_in], ended Stopped USER at 1
  183 logged_out compose other_wording 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  185 logged_out compose text_and_description_changed 46 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  193 versions web moved 24 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  195 versions web other_language 33 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  197 versions web row_missing 30 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  198 versions web popup_after 30 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  199 versions web other_kit 28 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  212 hebrew views scrolled_away 33 en: asked, asked "YourTurn", pressed [], ended Stopped USER at 1
  243 snackbar views popup_before 35 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  244 snackbar views slower_10 32 en: asked, asked "DidItWork", pressed [snackbar.save], ended Stopped USER at 1
  251 nested compose other_wording 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  253 nested compose text_and_description_changed 52 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  263 permission web other_language 39 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  264 permission web icon_instead_of_text 45 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  267 permission web other_kit 34 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  276 moving views twice 31 ru: asked, asked "Which", pressed [], ended Stopped USER at 1
  292 sends compose counters_changed 43 en: asked, asked "YourTurn", pressed [], ended Stopped USER at 1
  314 ads views scrolled_away 42 en: asked, asked "YourTurn", pressed [], ended Stopped USER at 1
  319 chat_voice compose other_wording 43 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  320 chat_voice compose id_changed 40 en: asked, asked "Which", pressed [people.row.anna], ended Stopped USER at 2
  321 chat_voice compose text_and_description_changed 58 en: asked, asked "Show", pressed [], ended Stopped USER at 1
After 9 of 42 shows the app asked once if a button costs something. The answer was no.
  slow compose en: Start training
  slow compose en: Start training
  web_form web ru: Отправить заявку
  web_form web ru: Отправить заявку
  hebrew views en: קבע תור
  icons compose ru: Слушать
  icons compose ru: Слушать
  sends compose en: Send
  ads views en: Download
```
