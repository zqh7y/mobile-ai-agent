```text
TEST DAYS   set=full   2026-12-27   commit 47e109e   Android 17 (API 37)
change                          days    right    asked   wrong
counters changed                  10   100.0%     0.0%       0
crashed                           10   100.0%     0.0%       0
dark                               9    88.9%     0.0%       0
date changed                       9    88.9%     0.0%       0
disabled first                    10   100.0%     0.0%       0
icon instead of text               9    55.6%    22.2%       0
id changed                        10    90.0%    10.0%       0
landscape                         10   100.0%     0.0%       0
logged out                         9    88.9%     0.0%       0
moved                              9    66.7%    11.1%       0
new row on top                    10   100.0%     0.0%       0
no id                             10    90.0%     0.0%       0
nothing changed                   10    80.0%     0.0%       0
opposite wording                  10    90.0%     0.0%       0
other case                         9    77.8%     0.0%       0
other kit                          9    55.6%    33.3%       0
other language                     9    11.1%    66.7%       0
other order                       10    80.0%     0.0%       0
other tab                          9    88.9%     0.0%       0
other wording                     10    40.0%    60.0%       0
popup after                        9    88.9%     0.0%       0
popup before                      10    70.0%    20.0%       0
prices changed                    10    90.0%     0.0%       0
resized                           10   100.0%     0.0%       0
row missing                        9    77.8%     0.0%       0
scrolled away                     10    80.0%    10.0%       0
slower 10                         10    80.0%    10.0%       0
slower 3                          10   100.0%     0.0%       0
target gone                       10   100.0%     0.0%       0
text 130                          10   100.0%     0.0%       0
text 200                          10    90.0%     0.0%       0
text and description changed      10    40.0%    60.0%       0
twice                             10    90.0%     0.0%       0
under keyboard                    10    80.0%    20.0%       0
TOTAL                            329    82.1%     9.4%       0

On 71 of the right days asking or leaving it alone was the right thing.
Not right:
  13 messages compose other_wording 16 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  15 messages compose text_and_description_changed 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  23 chat web moved 9 en: no show, asked "", pressed , ended
  24 chat web other_case 14 en: no show, asked "", pressed , ended
  25 chat web other_language 18 en: no show, asked "", pressed , ended
  26 chat web icon_instead_of_text 24 en: no show, asked "", pressed , ended
  27 chat web row_missing 15 en: no show, asked "", pressed , ended
  28 chat web popup_after 15 en: no show, asked "", pressed , ended
  29 chat web other_kit 13 en: no show, asked "", pressed , ended
  30 chat web dark 8 en: no show, asked "", pressed , ended
  31 chat web other_tab 13 en: no show, asked "", pressed , ended
  32 chat web date_changed 16 en: no show, asked "", pressed , ended
  33 chat web logged_out 14 en: no show, asked "", pressed , ended
  39 chat_open views popup_before 17 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  59 form web other_language 21 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  81 tabs compose other_wording 22 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  83 tabs compose text_and_description_changed 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  93 sheet web other_language 24 en: asked, asked "Show", pressed [sheet.open], ended Stopped USER at 2
  110 popup views scrolled_away 24 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  112 popup views under_keyboard 25 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  115 slow compose other_wording 25 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  117 slow compose text_and_description_changed 40 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  127 feed web other_language 27 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  128 feed web icon_instead_of_text 33 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  161 web_form web other_language 30 ru: asked, asked "Show", pressed [], ended Stopped USER at 1
  170 map views  17 en: no show, asked "", pressed , ended
  171 map views other_order 28 en: no show, asked "", pressed , ended
  172 map views opposite_wording 33 en: no show, asked "", pressed , ended
  173 map views no_id 22 en: no show, asked "", pressed , ended
  174 map views twice 22 en: no show, asked "", pressed , ended
  175 map views popup_before 29 en: no show, asked "", pressed , ended
  176 map views slower_10 26 en: no show, asked "", pressed , ended
  177 map views text_200 25 en: no show, asked "", pressed , ended
  178 map views scrolled_away 30 en: no show, asked "", pressed , ended
  179 map views prices_changed 31 en: no show, asked "", pressed , ended
  183 logged_out compose other_wording 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  185 logged_out compose text_and_description_changed 46 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  195 versions web other_language 33 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  227 icons_nameless web moved 27 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  233 icons_nameless web other_kit 31 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  238 snackbar views  23 en: no show, asked "", pressed , ended
  239 snackbar views other_order 34 en: no show, asked "", pressed , ended
  243 snackbar views popup_before 35 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  244 snackbar views slower_10 32 en: asked, asked "DidItWork", pressed [snackbar.save], ended Stopped USER at 1
  251 nested compose other_wording 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  253 nested compose text_and_description_changed 52 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  263 permission web other_language 39 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  264 permission web icon_instead_of_text 45 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  267 permission web other_kit 34 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  295 disabled web moved 33 en: no show, asked "", pressed , ended
  296 disabled web other_case 38 en: no show, asked "", pressed , ended
  297 disabled web other_language 42 en: no show, asked "", pressed , ended
  298 disabled web icon_instead_of_text 48 en: no show, asked "", pressed , ended
  299 disabled web row_missing 39 en: no show, asked "", pressed , ended
  301 disabled web other_kit 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  316 ads views under_keyboard 43 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  319 chat_voice compose other_wording 43 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  320 chat_voice compose id_changed 40 en: asked, asked "Which", pressed [people.row.anna], ended Stopped USER at 2
  321 chat_voice compose text_and_description_changed 58 en: asked, asked "Show", pressed [], ended Stopped USER at 1
```
