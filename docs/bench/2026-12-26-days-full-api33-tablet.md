```text
TEST DAYS   set=full   2026-12-26   commit 12fd107   Android 13 (API 33)
change                          days    right    asked   wrong
counters changed                  10    90.0%     0.0%       0
crashed                           10    90.0%     0.0%       0
dark                               9    77.8%    11.1%       0
date changed                       9    77.8%    11.1%       0
disabled first                    10    90.0%     0.0%       0
icon instead of text               9    44.4%    33.3%       0
id changed                        10    90.0%    10.0%       0
landscape                         10    90.0%     0.0%       0
logged out                         9    88.9%     0.0%       0
moved                              9    44.4%    33.3%       0
new row on top                    10    90.0%     0.0%       0
no id                             10    80.0%    20.0%       0
nothing changed                   10    70.0%    20.0%       0
opposite wording                  10   100.0%     0.0%       0
other case                         9    66.7%    11.1%       0
other kit                          9    33.3%    44.4%       0
other language                     9    11.1%    66.7%       0
other order                       10    80.0%    10.0%       0
other tab                          9    88.9%     0.0%       0
other wording                     10    40.0%    60.0%       0
popup after                        9    66.7%    11.1%       0
popup before                      10    50.0%    50.0%       0
prices changed                    10    80.0%    20.0%       0
resized                           10   100.0%     0.0%       0
row missing                        9    66.7%    11.1%       0
scrolled away                     10    70.0%    30.0%       0
slower 10                         10    70.0%    30.0%       0
slower 3                          10    90.0%     0.0%       0
target gone                       10   100.0%     0.0%       0
text 130                          10    90.0%     0.0%       0
text 200                          10    80.0%    20.0%       0
text and description changed      10    40.0%    60.0%       0
twice                             10    90.0%    10.0%       0
under keyboard                    10    80.0%    20.0%       0
TOTAL                            329    74.5%    17.3%       0

On 65 of the right days asking or leaving it alone was the right thing.
Not right:
  8 go_online views scrolled_away 15 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  13 messages compose other_wording 16 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  15 messages compose text_and_description_changed 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  23 chat web moved 9 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  24 chat web other_case 14 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  25 chat web other_language 18 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  26 chat web icon_instead_of_text 24 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  27 chat web row_missing 15 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  28 chat web popup_after 15 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  29 chat web other_kit 13 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  30 chat web dark 8 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  32 chat web date_changed 16 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  37 chat_open views no_id 10 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  39 chat_open views popup_before 17 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  50 contacts compose new_row_on_top 20 ru: trouble, asked "", pressed , ended  something broke inside the service
  51 contacts compose slower_3 14 ru: trouble, asked "", pressed , ended  something broke inside the service
  52 contacts compose text_130 14 ru: trouble, asked "", pressed , ended  something broke inside the service
  53 contacts compose landscape 15 ru: trouble, asked "", pressed , ended  something broke inside the service
  54 contacts compose counters_changed 22 ru: trouble, asked "", pressed , ended  something broke inside the service
  55 contacts compose disabled_first 20 ru: trouble, asked "", pressed , ended  something broke inside the service
  56 contacts compose crashed 13 ru: trouble, asked "", pressed , ended  something broke inside the service
  57 form web moved 12 en: no show, asked "", pressed , ended
  58 form web other_case 17 en: no show, asked "", pressed , ended
  59 form web other_language 21 en: no show, asked "", pressed , ended
  60 form web icon_instead_of_text 27 en: no show, asked "", pressed , ended
  61 form web row_missing 18 en: no show, asked "", pressed , ended
  62 form web popup_after 18 en: no show, asked "", pressed , ended
  63 form web other_kit 16 en: no show, asked "", pressed , ended
  64 form web dark 11 en: no show, asked "", pressed , ended
  65 form web other_tab 16 en: no show, asked "", pressed , ended
  66 form web date_changed 19 en: no show, asked "", pressed , ended
  67 form web logged_out 17 en: no show, asked "", pressed , ended
  81 tabs compose other_wording 22 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  83 tabs compose text_and_description_changed 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  93 sheet web other_language 24 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  102 popup views  11 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  107 popup views popup_before 23 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  108 popup views slower_10 20 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  110 popup views scrolled_away 24 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  112 popup views under_keyboard 25 ru: asked, asked "Popup", pressed [], ended Stopped USER at 1
  115 slow compose other_wording 25 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  117 slow compose text_and_description_changed 40 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  127 feed web other_language 27 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  128 feed web icon_instead_of_text 33 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  159 web_form web moved 21 ru: asked, asked "", pressed [], ended Done 1 []
  161 web_form web other_language 30 ru: asked, asked "Show", pressed [], ended Stopped USER at 1
  183 logged_out compose other_wording 31 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  185 logged_out compose text_and_description_changed 46 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  193 versions web moved 24 en: no show, asked "", pressed , ended
  194 versions web other_case 29 en: no show, asked "", pressed , ended
  195 versions web other_language 33 en: no show, asked "", pressed , ended
  196 versions web icon_instead_of_text 39 en: no show, asked "", pressed , ended
  197 versions web row_missing 30 en: no show, asked "", pressed , ended
  198 versions web popup_after 30 en: no show, asked "", pressed , ended
  199 versions web other_kit 28 en: no show, asked "", pressed , ended
  209 hebrew views popup_before 32 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  227 icons_nameless web moved 27 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  233 icons_nameless web other_kit 31 en: asked, asked "Which", pressed [], ended Stopped USER at 1
  238 snackbar views  23 en: no show, asked "", pressed , ended
  239 snackbar views other_order 34 en: no show, asked "", pressed , ended
  243 snackbar views popup_before 35 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  244 snackbar views slower_10 32 en: asked, asked "DidItWork", pressed [snackbar.save], ended Stopped USER at 1
  245 snackbar views text_200 31 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  247 snackbar views prices_changed 37 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  251 nested compose other_wording 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  253 nested compose text_and_description_changed 52 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  263 permission web other_language 39 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  264 permission web icon_instead_of_text 45 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  267 permission web other_kit 34 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  297 disabled web other_language 42 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  301 disabled web other_kit 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  306 ads views  29 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  307 ads views other_order 40 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  309 ads views no_id 34 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  310 ads views twice 34 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  311 ads views popup_before 41 en: asked, asked "Popup", pressed [], ended Stopped USER at 1
  312 ads views slower_10 38 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  313 ads views text_200 37 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  314 ads views scrolled_away 42 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  315 ads views prices_changed 43 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  316 ads views under_keyboard 43 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  319 chat_voice compose other_wording 43 en: asked, asked "Show", pressed [], ended Stopped USER at 1
  320 chat_voice compose id_changed 40 en: asked, asked "Which", pressed [people.row.anna], ended Stopped USER at 2
  321 chat_voice compose text_and_description_changed 58 en: asked, asked "Show", pressed [], ended Stopped USER at 1
```
