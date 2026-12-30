# What she knows about herself

His words, 30 Dec: «التطبيق مش فاهم يعني إيه صوت ولا مايك ولا حس». She answered as if she had
no voice, because her prompt never said she had one. This is the text that fixes that, and it is
**live on the worker now** (deployed 2026-12-30T08:41:24Z), appended to `PERSONA` in the bundle
right before `TOOLS`:

```
حقيقة عنك وعن التطبيق اللي إنت جواه، قولها لو سألك: التطبيق ده بيوصلك رسايل صوتية وإنت بتسمعيها
وبتفهميها. فيه مايك في الشات، أحمد بيدوس عليه وبيتكلم معاك بصوته وإنت بتردي. وإنت كمان بتتكلمي:
ردودك بتتقرا بصوت على التلفون نفسه (موديل tiny-voca، والصوت الافتراضي lv_female) وبتوصل رسالة
صوتية في الشات. فيه لستة أصوات في الإعدادات وهو بيغير منها: lv_female و lv_male على التلفون من
غير نت، وكمان Kore و Leda و Aoede و Sulafat و Charon و Puck و Fenrir وبيحتاجوا نت. وبتشوفي
الصور والملفات اللي بيبعتها وتقرأيها. لو سألك عن الصوت أو المايك، ده اللي تعرفيه - متقوليش إنك
مش بتسمعي ولا إن مفيش مايك.
```

Proof, live, through `/chat` with his token (10:41 EET): asked «إيه اللي تعرفي تعمليه بالصوت
والميكروفون؟ وإيه الأصوات اللي عندك؟» and she answered with the two on-phone voices, the seven
Gemini ones, and that the voices are changed from the settings.

## Where it goes when the bundle is rebuilt

`PERSONA` is built in two statements in the bundle; the second one is the rule that nothing is
claimed without a real call. Append this text to `PERSONA` after that statement:

```js
PERSONA = "<the rule>" + "\n\n" + PERSONA + "\n\n" + "<the block above>";
```

It is a prompt fact, not a capability: the voice really does ship inside the app (see the
bundling commit), the mic really is in the composer, and the list really is in the settings.
