# The 114 items, as registry rows

Every item in `docs/STATE.md` section 5, mapped to the row it becomes in the agent registry. This is the answer to "how does the app do 114 things": each one is a row, plus at most one handler, and the loop never changes.

| # | registry name | executor | approval (proposed) | verified by | state |
|---|---|---|---|---|---|
| 1 | `one_agent_not_a_feature_list` | server | never | the route answers 2xx with the field the answer needs | ready now |
| 2 | `finds_a_fix_when_it_hits_a_problem` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 3 | `reads_posts_reels_and_comments_on_the_fo` | server | never | the page text came back and the answer quotes it | blocked on him |
| 4 | `given_a_reel_or_post_reads_it_and_its_co` | server | always (speaks as him) | the file exists, is non-empty and opens | blocked on him |
| 5 | `reads_page_dms_on_the_four_platforms` | server | never | the page text came back and the answer quotes it | blocked on him |
| 6 | `publishes_a_post_product_or_video_on_his` | server | always (speaks as him) | the page text came back and the answer quotes it | blocked on him |
| 7 | `replies_to_comments_and_messages_on_the` | server | always (speaks as him) | the page text came back and the answer quotes it | blocked on him |
| 8 | `reply_limits_per_product_set_in_words` | server | amount | the tool returned ok with data, and the answer quotes it | ready now |
| 9 | `makes_an_account_and_a_page_from_a_phone` | server | always (speaks as him) | the tool returned ok with data, and the answer quotes it | ready now |
| 10 | `remembers_what_he_said_a_month_later` | server | never | the row reads back by meaning | ready now |
| 11 | `memory_about_anything_not_just_products` | server | never | the file exists, is non-empty and opens | ready now |
| 12 | `writes_its_own_memory_and_asks_before_ad` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 13 | `memory_on_drive_as_a_file_he_can_read` | server | never | the file exists, is non-empty and opens | needs a handler |
| 14 | `memory_survives_a_new_phone` | server | never | the row reads back by meaning | needs a handler |
| 15 | `answers_a_price_question_from_memory` | server | amount | the row reads back by meaning | needs a handler |
| 16 | `a_plan_for_the_channel` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 17 | `studies_why_a_channel_or_video_worked` | server | never | the route answers 2xx with the field the answer needs | ready now |
| 18 | `makes_a_short_or_an_episode_in_the_chann` | server | never | the file exists, is non-empty and opens | needs a handler |
| 19 | `executes_and_publishes_on_the_agreed_sch` | phone_fast | always (speaks as him) | the page text came back and the answer quotes it | blocked on him |
| 20 | `works_while_he_sleeps` | phone_fast | never | the route answers 2xx with the field the answer needs | needs a handler |
| 21 | `follows_the_pages_and_channel_without_op` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 22 | `builds_an_apk_updates_itself_rolls_back` | server | never | the route answers 2xx with the field the answer needs | blocked on him |
| 23 | `deletes_old_copies_and_repos_keeps_one_o` | server | always (deletes) | the route answers 2xx with the field the answer needs | ready now |
| 24 | `creates_a_repository_private_or_public` | server | new recipient | the tool returned ok with data, and the answer quotes it | ready now |
| 25 | `finds_a_tool_on_github_checks_its_licenc` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 26 | `updates_its_libraries` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 27 | `reads_a_failed_build_and_fixes_it` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 28 | `free_licensed_images_video_music_and_sou` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 29 | `a_second_opinion_from_his_own_chatgpt_an` | server | new recipient | the page text came back and the answer quotes it | blocked on him |
| 30 | `a_connections_page_with_a_connect_button` | server | new recipient | the route answers 2xx with the field the answer needs | needs a handler |
| 31 | `the_app_never_makes_accounts_and_never_l` | server | always (deletes) | the file exists, is non-empty and opens | ready now |
| 32 | `each_row_shows_whether_it_is_linked` | server | new recipient | the tool returned ok with data, and the answer quotes it | needs a handler |
| 33 | `a_new_service_is_added_by_saying_link` | server | new recipient | the tool returned ok with data, and the answer quotes it | needs a handler |
| 34 | `passwords_in_a_vault_a_secure_link_he_wr` | server | new recipient | the tool returned ok with data, and the answer quotes it | needs a handler |
| 35 | `no_fingerprint_or_password_to_open_the_a` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 36 | `place_reminders` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 37 | `payment_and_booking` | server | amount | the tool returned ok with data, and the answer quotes it | needs a handler |
| 38 | `google_health_or_fit_with_a_food_or_trai` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 39 | `asks_several_models_and_joins_the_answer` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 40 | `publishes_at_once_or_shows_the_post_firs` | server | always (speaks as him) | the tool returned ok with data, and the answer quotes it | needs a handler |
| 41 | `every_payment_needs_his_word_or_a_ceilin` | server | amount | the tool returned ok with data, and the answer quotes it | needs a handler |
| 42 | `tiktok_developer_account_deferred` | server | new recipient | the tool returned ok with data, and the answer quotes it | blocked on him |
| 43 | `the_youtube_agent_skill_pack` | server | never | the file exists, is non-empty and opens | ready now |
| 44 | `gmail_calendar_and_drive` | phone_fast | new recipient | the route answers 2xx with the field the answer needs | needs a handler |
| 45 | `youtube_upload_on_a_schedule` | server | never | the route answers 2xx with the field the answer needs | ready now |
| 46 | `github_repo_libraries_apk_on_the_server` | server | never | the route answers 2xx with the field the answer needs | ready now |
| 47 | `facebook_page_publish_and_read_comments` | server | always (speaks as him) | the page text came back and the answer quotes it | blocked on him |
| 48 | `instagram_publish_read_comments_reply` | server | always (speaks as him) | the route answers 2xx with the field the answer needs | blocked on him |
| 49 | `tiktok_publish` | server | always (speaks as him) | the route answers 2xx with the field the answer needs | blocked on him |
| 50 | `spotify_playlists_and_library` | server | never | the route answers 2xx with the field the answer needs | blocked on him |
| 51 | `anghami_songs_and_playlists` | server | never | the tool returned ok with data, and the answer quotes it | blocked on him |
| 52 | `shopify_products_and_orders` | server | new recipient | the tool returned ok with data, and the answer quotes it | blocked on him |
| 53 | `zoom_meetings` | server | never | the tool returned ok with data, and the answer quotes it | dropped at his word |
| 54 | `sheets_docs_contacts_slides` | server | never | the file exists, is non-empty and opens | needs a handler |
| 55 | `google_photos_files_and_lens_text_out_of` | server | new recipient | the file exists, is non-empty and opens | ready now |
| 56 | `google_health_or_fit` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 57 | `web_search_with_the_source` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 58 | `a_browser_that_works_on_sites` | phone_fast | never | the file exists, is non-empty and opens | needs a handler |
| 59 | `a_music_and_sound_library` | phone_fast | never | the route answers 2xx with the field the answer needs | needs a handler |
| 60 | `publishes_sites_and_returns_a_link` | server | always (speaks as him) | the route answers 2xx with the field the answer needs | needs a handler |
| 61 | `models_gemini_and_openrouter_plus_the_co` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 62 | `the_build_server` | server | never | the route answers 2xx with the field the answer needs | blocked on him |
| 63 | `a_signed_apk_that_updates_over_the_old_o` | server | never | the tool returned ok with data, and the answer quotes it | blocked on him |
| 64 | `installs_a_tool_from_github_with_a_licen` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 65 | `draws_another_app_s_screens_on_the_serve` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 66 | `connections_page_rows_and_state` | server | new recipient | the tool returned ok with data, and the answer quotes it | needs a handler |
| 67 | `app_registration_at_github_spotify_and_m` | server | never | the route answers 2xx with the field the answer needs | blocked on him |
| 68 | `memory_a_fast_store_plus_a_drive_file` | server | never | the row reads back by meaning | ready now |
| 69 | `the_replies_engine` | server | always (speaks as him) | the tool returned ok with data, and the answer quotes it | ready now |
| 70 | `chat_bubble_text_outside_its_bounds` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 71 | `a_facebook_page_he_administers` | server | always (speaks as him) | the tool returned ok with data, and the answer quotes it | blocked on him |
| 72 | `an_instagram_business_or_creator_account` | server | new recipient | the tool returned ok with data, and the answer quotes it | blocked on him |
| 73 | `the_channel_with_the_app_added_as_manage` | server | new recipient | the tool returned ok with data, and the answer quotes it | blocked on him |
| 74 | `approving_the_youtube_app_from_testing_t` | server | never | the tool returned ok with data, and the answer quotes it | blocked on him |
| 75 | `tiktok_sign_in_by_password` | server | new recipient | the page text came back and the answer quotes it | blocked on him |
| 76 | `a_real_phone_permissions_vault_sign_in` | server | never | the tool returned ok with data, and the answer quotes it | blocked on him |
| 77 | `a_wider_scope_github_button` | server | new recipient | the route answers 2xx with the field the answer needs | blocked on him |
| 78 | `facebook_customer_messages_through_the_b` | server | always (speaks as him) | the page text came back and the answer quotes it | blocked on him |
| 79 | `tiktok_comments_and_messages_through_the` | server | always (speaks as him) | the route answers 2xx with the field the answer needs | blocked on him |
| 80 | `a_tiktok_post_through_the_browser_withou` | server | always (speaks as him) | the file exists, is non-empty and opens | blocked on him |
| 81 | `instagram_from_a_personal_account` | server | new recipient | the route answers 2xx with the field the answer needs | blocked on him |
| 82 | `spotify` | server | never | the route answers 2xx with the field the answer needs | blocked on him |
| 83 | `reads_his_own_page_s_posts` | server | never | the page text came back and the answer quotes it | blocked on him |
| 84 | `reads_competitors_posts_and_compares` | server | never | the page text came back and the answer quotes it | blocked on him |
| 85 | `checks_an_instagram_account_is_a_tester` | server | new recipient | the tool returned ok with data, and the answer quotes it | blocked on him |
| 86 | `the_app_s_own_browser_open_read_tap_type` | server | new recipient | the file exists, is non-empty and opens | needs a handler |
| 87 | `decides_where_the_browser_runs_and_how_a` | server | new recipient | the route answers 2xx with the field the answer needs | needs a handler |
| 88 | `in_app_browser_with_a_permanent_profile` | server | never | the file exists, is non-empty and opens | needs a handler |
| 89 | `controls_the_android_screen_itself` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 90 | `customers_and_ads` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 91 | `deep_google_read_and_write_mail_and_cale` | server | new recipient | the route answers 2xx with the field the answer needs | needs a handler |
| 92 | `several_jobs_at_once_each_with_its_own_s` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 93 | `no_done_without_proof` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 94 | `voice_calls_she_calls_speaks_and_hears` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 95 | `signing_documents` | server | never | the page text came back and the answer quotes it | needs a handler |
| 96 | `presentations` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 97 | `job_applications` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 98 | `a_live_voice_call_inside_the_app_voip` | server | never | the tool returned ok with data, and the answer quotes it | dropped at his word |
| 99 | `a_messenger_call_from_the_browser` | server | never | the page text came back and the answer quotes it | needs a handler |
| 100 | `a_memory_file_and_an_update_loop` | server | never | the route answers 2xx with the field the answer needs | needs a handler |
| 101 | `motion_graphics` | phone_fast | never | the route answers 2xx with the field the answer needs | needs a handler |
| 102 | `a_live_voice_conversation_in_the_app` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 103 | `a_safe_payment_method_that_works_in_egyp` | server | amount | the tool returned ok with data, and the answer quotes it | needs a handler |
| 104 | `the_app_keeps_its_own_source_and_its_sig` | server | never | the tool returned ok with data, and the answer quotes it | blocked on him |
| 105 | `a_pen_test_of_every_route` | server | new recipient | the file exists, is non-empty and opens | ready now |
| 106 | `a_security_review_of_secrets_and_routes` | server | new recipient | the tool returned ok with data, and the answer quotes it | ready now |
| 107 | `a_code_review_of_the_safety_gates` | server | never | the tool returned ok with data, and the answer quotes it | ready now |
| 108 | `the_six_interface_standards` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 109 | `a_recitation_video` | server | never | the file exists, is non-empty and opens | needs a handler |
| 110 | `voice_dialect_and_identity` | server | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 111 | `a_sound_effects_tool` | phone_fast | never | the tool returned ok with data, and the answer quotes it | needs a handler |
| 112 | `an_ad_video_template` | server | amount | the file exists, is non-empty and opens | needs a handler |
| 113 | `learns_a_video_style_from_a_file_or_a_li` | server | new recipient | the file exists, is non-empty and opens | needs a handler |
| 114 | `every_project_starts_with_a_live_discuss` | server | never | the file exists, is non-empty and opens | needs a handler |

## Counts

- **114 items**: 24 ready now, 54 need a handler, 34 blocked on him, 2 dropped at his word.
- executor: 101 server, 13 phone_fast, 0 phone_slow.
- approval, as a proposal: 68 never (a read cannot cost him anything), 15 always because it speaks or publishes as him, 2 always because it deletes, 6 amount, 23 new recipient.

## The rules this table was built with

The **approval** column is a proposal, not a rule - he said the rules are his, so it goes to him as a yes, no or change. It follows one stated rule: a read is `never`; anything that speaks or publishes as him is `always`; anything that deletes is `always`; anything that spends is `amount`; anything that touches an account is `new recipient`.

The **executor** column follows where the capability actually lives: a phone-only capability (camera, notifications, the screen, the clipboard, device files, motion, places, reminders) is `phone_fast`; everything else runs in the worker, including the browser tools, which use the server browser.

The **verified by** column is what has to be true before a result is allowed into the model: a 2xx with the field the answer needs, a file that opens, a memory row that reads back, a page whose text the answer quotes.
