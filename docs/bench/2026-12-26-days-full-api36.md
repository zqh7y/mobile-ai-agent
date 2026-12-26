```text
TEST DAYS   set=full   2026-12-26   commit 12fd107   Android 16 (API 36)
change                          days    right    asked   wrong
counters changed                  10    90.0%    10.0%       0
crashed                           10   100.0%     0.0%       0
dark                               9    66.7%    22.2%       0
date changed                       9    88.9%     0.0%       0
disabled first                    10    90.0%    10.0%       0
icon instead of text               9    33.3%    44.4%       0
id changed                        10    90.0%    10.0%       0
landscape                         10   100.0%     0.0%       0
logged out                         9    88.9%     0.0%       0
moved                              9    44.4%    33.3%       0
new row on top                    10    90.0%    10.0%       0
no id                             10   100.0%     0.0%       0
nothing changed                   10    90.0%     0.0%       0
opposite wording                  10   100.0%     0.0%       0
other case                         9    55.6%    22.2%       0
other kit                          9    22.2%    55.6%       0
other language                     9    33.3%    44.4%       0
other order                       10    90.0%     0.0%       0
other tab                          9    88.9%     0.0%       0
other wording                     10    40.0%    60.0%       0
popup after                        9    55.6%    22.2%       0
popup before                      10    80.0%    20.0%       0
prices changed                    10   100.0%     0.0%       0
resized                           10   100.0%     0.0%       0
row missing                        9    55.6%    11.1%       1
scrolled away                     10    80.0%    20.0%       0
slower 10                         10    90.0%    10.0%       0
slower 3                          10   100.0%     0.0%       0
target gone                       10   100.0%     0.0%       0
text 130                          10   100.0%     0.0%       0
text 200                          10   100.0%     0.0%       0
text and description changed      10    40.0%    60.0%       0
twice                             10   100.0%     0.0%       0
under keyboard                    10    80.0%    20.0%       0
TOTAL                            329    79.6%    14.0%       1

On 74 of the right days asking or leaving it alone was the right thing.
Not right:
  13 messages compose other_wording 16 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  15 messages compose text_and_description_changed 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  20 messages compose counters_changed 19 en: asked, asked "", pressed [], ended Done 1 []
  21 messages compose disabled_first 17 en: asked, asked "", pressed [], ended Done 1 []
  23 chat web moved 9 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  24 chat web other_case 14 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  26 chat web icon_instead_of_text 24 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  27 chat web row_missing 15 en: wrong, asked "", pressed [people.row.david, chat.send, sent to people.row.david], ended Done 4 []
  28 chat web popup_after 15 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  29 chat web other_kit 13 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  30 chat web dark 8 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  39 chat_open views popup_before 17 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  59 form web other_language 21 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  60 form web icon_instead_of_text 27 en: asked, asked "Which", pressed [], ended Stopped USER at 2
  81 tabs compose other_wording 22 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  83 tabs compose text_and_description_changed 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  91 sheet web moved 15 en: asked, asked "", pressed [nothing at 688 1153, nothing at 541 1771], ended Done 3 []
  92 sheet web other_case 20 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  93 sheet web other_language 24 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  94 sheet web icon_instead_of_text 30 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  95 sheet web row_missing 21 en: asked, asked "", pressed [nothing at 688 1153, nothing at 541 1771], ended Done 3 []
  96 sheet web popup_after 21 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  97 sheet web other_kit 19 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  98 sheet web dark 14 en: asked, asked "Show", pressed [sheet.open], ended Stopped USER at 2
  110 popup views scrolled_away 24 ru: asked, asked "", pressed [], ended Done 1 [Already]
  112 popup views under_keyboard 25 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  115 slow compose other_wording 25 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  117 slow compose text_and_description_changed 40 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  125 feed web moved 18 en: no show, asked "", pressed , ended
  126 feed web other_case 23 en: no show, asked "", pressed , ended
  127 feed web other_language 27 en: no show, asked "", pressed , ended
  128 feed web icon_instead_of_text 33 en: no show, asked "", pressed , ended
  129 feed web row_missing 24 en: no show, asked "", pressed , ended
  130 feed web popup_after 24 en: no show, asked "", pressed , ended
  131 feed web other_kit 22 en: no show, asked "", pressed , ended
  132 feed web dark 17 en: no show, asked "", pressed , ended
  133 feed web other_tab 22 en: no show, asked "", pressed , ended
  134 feed web date_changed 25 en: no show, asked "", pressed , ended
  135 feed web logged_out 23 en: no show, asked "", pressed , ended
  161 web_form web other_language 30 ru: asked, asked "Show", pressed [], ended Stopped USER at 1
  178 map views scrolled_away 30 en: asked, asked "DidItWork", pressed [map.zoom_in], ended Stopped USER at 1
  183 logged_out compose other_wording 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  185 logged_out compose text_and_description_changed 46 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  193 versions web moved 24 en: no show, asked "", pressed , ended
  194 versions web other_case 29 en: no show, asked "", pressed , ended
  195 versions web other_language 33 en: no show, asked "", pressed , ended
  196 versions web icon_instead_of_text 39 en: no show, asked "", pressed , ended
  197 versions web row_missing 30 en: no show, asked "", pressed , ended
  198 versions web popup_after 30 en: no show, asked "", pressed , ended
  199 versions web other_kit 28 en: no show, asked "", pressed , ended
  227 icons_nameless web moved 27 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  233 icons_nameless web other_kit 31 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  238 snackbar views  23 en: no show, asked "", pressed , ended
  239 snackbar views other_order 34 en: no show, asked "", pressed , ended
  243 snackbar views popup_before 35 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  244 snackbar views slower_10 32 en: asked, asked "DidItWork", pressed [snackbar.save], ended Stopped USER at 1
  251 nested compose other_wording 37 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  253 nested compose text_and_description_changed 52 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  254 nested compose new_row_on_top 38 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  263 permission web other_language 39 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  264 permission web icon_instead_of_text 45 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  267 permission web other_kit 34 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  301 disabled web other_kit 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  316 ads views under_keyboard 43 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  319 chat_voice compose other_wording 43 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  320 chat_voice compose id_changed 40 en: asked, asked "Which", pressed [people.row.anna], ended Stopped USER at 2
  321 chat_voice compose text_and_description_changed 58 en: asked, asked "Show", pressed [], ended Stopped USER at 1
```
