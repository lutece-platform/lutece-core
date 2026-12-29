<#function getDefaultLang>
<#local defaultLang = dskey('portal.theme.site_property.menu.translate.lang')!'fr'>
<#-- dskey may return the literal 'DS Value Missing' placeholder when the key is
     not set, in which case the FreeMarker default (!'fr') does not apply. Guard
     against it so the anti-flash logic in translationHead does not hide <body>
     for the whole safety-net timeout on every load. -->
<#if !defaultLang?has_content || defaultLang == 'DS Value Missing'><#local defaultLang = 'fr'></#if>
<#return defaultLang>
</#function>
<#function getAllowedLangs>
<#local langsConfig = dskey('portal.theme.site_property.menu.translate.langs.textblock')>
<#local defaultLang = getDefaultLang()>
<#local allowedLangs = []>
<#if langsConfig?? && langsConfig?trim != ''>
<#list langsConfig?split(',') as item>
<#local trimmed = item?trim>
<#if trimmed?has_content><#local allowedLangs = allowedLangs + [trimmed?lower_case]></#if>
</#list>
</#if>
<#local allowedLangs = allowedLangs + [defaultLang?lower_case] >
<#return allowedLangs>
</#function>
<#macro translationMenu>
<#local langSearch = dskey('portal.theme.site_property.menu.translate.search.checkbox')!'0'>
<#local defaultLang = getDefaultLang()>
<#local allowedLangs = getAllowedLangs()>
<#-- Skip the menu entirely when no language is configured, or only the default one -->
<#if allowedLangs?size == 0 || (allowedLangs?size == 1 && allowedLangs[0]?lower_case == defaultLang?lower_case)><#return></#if>
<#local availableLangs = [
    { 'code': 'fr',    'label': '🇫🇷 Français' },
    { 'code': 'en',    'label': '🇬🇧 English' },
    { 'code': 'de',    'label': '🇩🇪 Deutsch' },
    { 'code': 'nl',    'label': '🇳🇱 Nederlands' },
    { 'code': 'it',    'label': '🇮🇹 Italiano' },
    { 'code': 'es',    'label': '🇪🇸 Español' },
    { 'code': 'pt',    'label': '🇵🇹 Português' },
    { 'code': 'mt',    'label': '🇲🇹 Malti' },
    { 'code': 'ga',    'label': '🇮🇪 Gaeilge' },
    { 'code': 'da',    'label': '🇩🇰 Dansk' },
    { 'code': 'sv',    'label': '🇸🇪 Svenska' },
    { 'code': 'fi',    'label': '🇫🇮 Suomi' },
    { 'code': 'el',    'label': '🇬🇷 Ελληνικά' },
    { 'code': 'ro',    'label': '🇷🇴 Română' },
    { 'code': 'hr',    'label': '🇭🇷 Hrvatski' },
    { 'code': 'sl',    'label': '🇸🇮 Slovenščina' },
    { 'code': 'cs',    'label': '🇨🇿 Čeština' },
    { 'code': 'sk',    'label': '🇸🇰 Slovenčina' },
    { 'code': 'hu',    'label': '🇭🇺 Magyar' },
    { 'code': 'pl',    'label': '🇵🇱 Polski' },
    { 'code': 'bg',    'label': '🇧🇬 Български' },
    { 'code': 'lt',    'label': '🇱🇹 Lietuvių' },
    { 'code': 'lv',    'label': '🇱🇻 Latviešu' },
    { 'code': 'et',    'label': '🇪🇪 Eesti' },
    { 'code': 'tr',    'label': '🇹🇷 Türkçe' },
    { 'code': 'ru',    'label': '🇷🇺 Русский' },
    { 'code': 'ar',    'label': '🇸🇦 العربية' },
    { 'code': 'zh-CN', 'label': '🇨🇳 中文' },
    { 'code': 'ja',    'label': '🇯🇵 日本語' },
    { 'code': 'ko',    'label': '🇰🇷 한국어' }
]>
<#local defaultLangLabel = defaultLang>
<#list availableLangs as l><#if l.code?lower_case == defaultLang><#local defaultLangLabel = l.label><#break></#if>
</#list>
<li class="nav-item dropdown">
    <button class="btn btn-sm btn-outline-primary dropdown-toggle notranslate lang-btn" translate="no" type="button" data-bs-toggle="dropdown" aria-expanded="false">
    ${defaultLangLabel}
    </button>
    <ul class="dropdown-menu dropdown-menu-end p-0 notranslate" translate="no" style="min-width:260px">
        <li class="px-3 py-2 border-bottom small text-wrap">#i18n{portal.theme.labelTranslateNotice}</li>
        <#if langSearch == '1'><li class="lang-search-li"><input type="text" class="form-control form-control-sm border-0 border-bottom rounded-0" id="lang-search" placeholder="Search..." autocomplete="off"></li></#if>
        <#list availableLangs as l>
            <#if allowedLangs?seq_contains(l.code?lower_case)>
                <#local itemClass = 'nav-link dropdown-item' + (l.code?lower_case == defaultLang)?then(' active', '')>
                <li class="nav-item"><a class="${itemClass}" href="#" data-lang="${l.code}">${l.label}</a></li>
            </#if>
        </#list>
    </ul>
</li>
</#macro>
<#--
    Anti-flash (FOUC) guard, meant to be rendered as early as possible in <head>.
    When a non-default translation is going to be applied (choice of the visitor in the
    menu, or browser language when the site allows it), we hide <body> before the first paint
    so the user never sees the untranslated content. The page is revealed as soon as
    Google Translate flags <html> as translated, with a safety timeout as fallback.
-->
<#macro translationHead>
<#local defaultLang = getDefaultLang()>
<#local allowedLangs = getAllowedLangs()>
<#-- Nothing to translate: no extra language configured beyond the default -->
<#if allowedLangs?size == 0 || (allowedLangs?size == 1 && allowedLangs[0]?lower_case == defaultLang?lower_case)><#return></#if>
<style>html.lang-translating body{visibility:hidden!important}</style>
<@translationLang />
<script blocking="render">
(function() {
    if (!getTranslationLang()) return;
    var html = document.documentElement;
    html.classList.add('lang-translating');
    function reveal() { html.classList.remove('lang-translating'); }
    // Google Translate adds `translated-ltr`/`translated-rtl` on <html> once applied.
    var obs = new MutationObserver(function() {
        if (html.classList.contains('translated-ltr') || html.classList.contains('translated-rtl')) {
            obs.disconnect();
            setTimeout(reveal, 80);
        }
    });
    obs.observe(html, { attributes: true, attributeFilter: ['class'] });
    // Safety net: never keep the page hidden for more than 3s.
    setTimeout(function() { obs.disconnect(); reveal(); }, 3000);
})();
</script>
</#macro>
<#--
    Language to translate the page into, or null: the one chosen by the visitor in the menu.
    Translating sends the text of the page to Google, including the personal data displayed: the language
    of the browser is used without asking only when the site property menu.translate.auto.checkbox is on.
-->
<#macro translationLang>
<script>
function getTranslationLang() {
    var choice = null;
    try { choice = localStorage.getItem('userLangChoice'); } catch (e) { /* storage blocked */ }
    var allowed = [<#list getAllowedLangs() as l>'${l?js_string?no_esc}'<#sep>, </#list>];
<#if dskey('portal.theme.site_property.menu.translate.auto.checkbox') == '1'>
    if (!choice) choice = (navigator.language || '').substring(0, 2);
</#if>
    return choice && choice !== '${getDefaultLang()?js_string?no_esc}' && allowed.indexOf(choice.toLowerCase()) >= 0 ? choice : null;
}
</script>
</#macro>
<#macro translationInit>
<#local langSearch = dskey('portal.theme.site_property.menu.translate.search.checkbox')!'0'>
<#local defaultLang = getDefaultLang()>
<#local allowedLangs = getAllowedLangs()>
<#-- Skip the menu entirely when no language is configured, or only the default one -->
<#if allowedLangs?size == 0 || (allowedLangs?size == 1 && allowedLangs[0]?lower_case == defaultLang?lower_case)><#return></#if>
<div id="google_translate_element" style="display:none;"></div>
<@translationLang />
<script  blocking="render" >
const defaultLang = '${defaultLang?js_string?no_esc}';

// Called only when the page has to be translated
let isGoogleLoaded = false;
function loadGoogleTranslate() {
    if (isGoogleLoaded) return;
    isGoogleLoaded = true;
    let script = document.createElement('script');
    script.src = 'https://translate.google.com/translate_a/element.js?cb=googleTranslateElementInit';
    // Google unreachable: show the page at once, not translated
    script.onerror = function() { document.documentElement.classList.remove('lang-translating'); };
    document.head.appendChild(script);
}

function googleTranslateElementInit() {
    new google.translate.TranslateElement({
        pageLanguage: defaultLang,
        autoDisplay: false
    }, 'google_translate_element');
}

function translatePage(lang) {
    loadGoogleTranslate();
    let attempts = 0;
    let tryTranslate = setInterval(function() {
        let combo = document.querySelector('.goog-te-combo');
        // the list is empty while Google is loading: too early, the choice would be lost
        if (combo && Array.from(combo.options).some(function(option) { return option.value === lang; })) {
            combo.value = lang;
            combo.dispatchEvent(new Event('change'));
            clearInterval(tryTranslate);
        }
        if (++attempts > 50) clearInterval(tryTranslate);
    }, 100);
}

function getStoredLang() {
    let re = new RegExp('googtrans=\\/' + defaultLang + '\\/([^;]+)');
    let match = document.cookie.match(re);
    return match ? match[1] : null;
}

function syncDropdownToLang(lang) {
    let items = document.querySelectorAll('[data-lang="' + lang + '"]');
    
    if (!items) return;
    items.forEach( function( item ){

        let btnLang = document.querySelectorAll('.lang-btn');
        if (!btnLang) return;
        btnLang.forEach( function(btn){
            btn.textContent = item.textContent;
            document.querySelectorAll('[data-lang]').forEach(function(el) { el.classList.remove('active'); });
            item.classList.add('active');
        });
    });
}

// Google Translate forces `body { top: 40px }` inline after each translation
// to make room for its banner. We keep the banner hidden via CSS, so we also
// clear any inline top/position that Google sets on <body>.
function resetBodyOffset() {
    if (document.body.style.top) document.body.style.top = '';
    if (document.body.style.position) document.body.style.position = '';
}

document.addEventListener('DOMContentLoaded', function() {
    resetBodyOffset();
    new MutationObserver(resetBodyOffset).observe(document.body, {
        attributes: true,
        attributeFilter: ['style']
    });

    let themeSwitch = document.getElementById('theme-switch');
    let isDark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
    if (isDark && themeSwitch) {
        themeSwitch.checked = true;
    }

    document.querySelectorAll('[data-lang]').forEach(function(item) {
        item.addEventListener('click', function(e) {
            e.preventDefault();
            let lang = item.getAttribute('data-lang');
            let btnLang = document.querySelectorAll('.lang-btn');
            btnLang.forEach( function(btn){
                btn.textContent = item.textContent;
                document.querySelectorAll('[data-lang]').forEach(function(el) { el.classList.remove('active'); });
                item.classList.add('active');
                bootstrap.Dropdown.getOrCreateInstance(btn).hide();
                try { localStorage.setItem('userLangChoice', lang); } catch (e) { /* storage blocked */ }
                if (lang === defaultLang) {
                    // Reset to original: remove Google Translate cookie on all domain levels and reload
                    let expiry = 'googtrans=; expires=Thu, 01 Jan 1970 00:00:00 UTC; path=/';
                    document.cookie = expiry + ';';
                    let parts = location.hostname.split('.');
                    for (let i = 0; i < parts.length - 1; i++) {
                        document.cookie = expiry + '; domain=.' + parts.slice(i).join('.');
                    }
                    location.reload();
                } else {
                    translatePage(lang);
                }
            });
        });
    });
<#if langSearch == '1'>
    // Language search filter
    let langSearch = document.getElementById('lang-search');
    langSearch.addEventListener('input', function() {
        let query = this.value.toLowerCase();
        document.querySelectorAll('[data-lang]').forEach(function(item) {
            let text = item.textContent.toLowerCase();
            item.closest('li').style.display = text.includes(query) ? '' : 'none';
        });
    });
    
    let btnLang = document.querySelectorAll('.lang-btn');
    btnLang.forEach( function(btn){
        btn.addEventListener('shown.bs.dropdown', function() {
            langSearch.value = '';
            langSearch.dispatchEvent(new Event('input'));
            langSearch.focus();
        });
    });
</#if>
    // Language already chosen on this page or another one (or language of the browser, when the site allows it)
    let lang = getTranslationLang();
    if (lang) {
        syncDropdownToLang(lang);
        if (getStoredLang() === lang) {
            loadGoogleTranslate(); // applies its own cookie
        } else {
            translatePage(lang);
        }
    }
});
</script>
</#macro>