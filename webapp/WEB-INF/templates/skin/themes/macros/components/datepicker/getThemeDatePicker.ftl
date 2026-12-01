<#-- THEME DATE PICKER COMPONENT                                  -->
<#-- getThemeDatePicker                                           -->
<#-- https://mymth.github.io/vanillajs-datepicker/                -->
<#-- ------------------------------------------------------------ -->
<#-- @tag     | date, datepicker                                  -->
<#-- ------------------------------------------------------------ -->
<#-- @summary | Add datepicker with flatpickr lib                 -->
<#-- ------------------------------------------------------------ -->
<#-- @param idField       | mandatory |                           -->
<#-- @param inputFormat   | ''        |                           -->
<#-- @param format        | ''        |                           -->
<#-- @param showFormat    | ''        |                           -->
<#-- @param minDate       | ''        |                           -->
<#-- @param maxDate       | ''        |                           -->
<#-- @param defaultDate   | ''        |                           -->
<#-- @param title         | ''        |                           -->
<#-- @param time          | false     |                           --> 
<#-- @param range         | false     |                           --> 
<#-- @param rangeIdWrapper| 'dtRange' |                           -->
<#-- @param rangeErrorMsg | ''        | range: message when the end date is typed before the start date -->
<#-- @param customArrows  | ['<svg xmlns="http://www.w3.org/2000/svg" class="icon icon-tabler icon-tabler-chevron-left" width="24" height="24" viewBox="0 0 24 24" stroke-width="2" stroke="currentColor" fill="none" stroke-linecap="round" stroke-linejoin="round"><path stroke="none" d="M0 0h24v24H0z" fill="none"></path><polyline points="15 6 9 12 15 18"></polyline></svg>','<svg xmlns="http://www.w3.org/2000/svg" class="icon icon-tabler icon-tabler-chevron-right" width="24" height="24" viewBox="0 0 24 24" stroke-width="2" stroke="currentColor" fill="none" stroke-linecap="round" stroke-linejoin="round"><path stroke="none" d="M0 0h24v24H0z" fill="none"></path><polyline points="9 6 15 12 9 18"></polyline></svg>'] |  -->
<#-- @param options       | {}        |                           -->
<#-- ------------------------------------------------------------ -->
<#-- @nested              | true      | Shows default page menu, but can other item can be add using @mainNavItem macro. -->
<#-- ------------------------------------------------------------ -->
<#macro getThemeDatePicker idField format='' showFormat='' minDate='' maxDate='' defaultDate='' title='' time=false range=false rangeIdWrapper='dtRange' rangeErrorMsg='' customArrows=['<svg width="28" height="28" viewBox="0 0 28 28" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M12.4849 14.5271L17.8516 19.8938L15.6907 22.0547L8.16309 14.5271L15.6907 6.99955L17.8516 9.16045L12.4849 14.5271Z" fill="#071F32"/></svg>','<svg width="28" height="28" viewBox="0 0 28 28" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M15.5151 13.4729L10.1484 8.10621L12.3093 5.94531L19.8369 13.4729L12.3093 21.0004L10.1484 18.8395L15.5151 13.4729Z" fill="#071F32"/></svg>'] options={} deprecated...>
<@deprecatedWarning args=deprecated />
<#if isDatePickerLoaded?? && isDatePickerLoaded>
<#else>
<#global isDatePickerLoaded = true />
<@initThemeDatePicker />
</#if>
<#local dtThemeOptions = ( dskey('portal.theme.site_property.config.datepicker.textblock')!'' )?string />
<script>
document.addEventListener('DOMContentLoaded', (e) => {
  const customOptions = {<#if options?size gt 0><#list options as opt, val>${opt} : <#if val?is_boolean || val?is_number>${val?c}<#elseif val?is_string>'${val?js_string?no_esc}'<#elseif val?is_sequence>[<#list val as item><#if item?is_boolean || item?is_number>${item?c}<#elseif item?is_string>'${item?js_string?no_esc}'</#if><#sep>,</#list>]</#if>,</#list></#if> };
  const themeOptions = {<#if !dtThemeOptions?starts_with('DS Value')>${dtThemeOptions?no_esc}</#if>};
  const dtLocale = navigator.language.split('-')[0] == 'en' ? 'en' : navigator.language.split('-')[0];
  
  <#-- The display format follows the language of the page, as the format hint and the typing help of cInputDate: 31 December written by
       the browser in that language gives the order and the separator (en: mm/dd/yyyy, fr: dd/mm/yyyy) -->
  const dtPageLang = document.documentElement.lang || navigator.language;
  const dtYear = new Date().getFullYear();
  const dtSample = new Date(dtYear, 11, 31).toLocaleDateString(dtPageLang);
  const dtPageFormat = /^[0-9]+[^0-9][0-9]+[^0-9][0-9]+$/.test(dtSample)
      ? dtSample.replace('31', 'dd').replace('12', 'mm').replace(String(dtYear), 'yyyy') : getDatePickerDateFormat( dtLocale );
  let showFormat=<#if !showFormat?has_content>dtPageFormat<#else>'${showFormat?js_string?no_esc}'</#if>;
  <#-- The server parses dates on a per locale basis. The formats here much match those specified by lutece.format.date.short -->
  let dataFormat=<#if !format?has_content>'yyyy-m-d 00:00:00' // Default for most DB<#else>'${format?js_string?no_esc}'</#if>;
  const defaultOptions = {
      autohide: true,
      buttonClass: 'btn',
      dataFormat: dataFormat,
      dateDelimiter: '|', // Delimiter for mutlidate
      daysOfWeekDisabled: [],
      defaultViewDate: 'today',
      clearButton: true, 
      enableReadOnly: true,
      format: showFormat,
      language: <#noparse>`${navigator.language.split('-')[0]}`</#noparse>,
      minDate: null,     
      maxDate: null,     
      maxNumberOfDate: 1,
      nextArrow: '${customArrows[1]?js_string?no_esc}',
      orientation: 'auto',
      prevArrow: '${customArrows[0]?js_string?no_esc}',
      pickLevel: 0, // 0 - Days 1 - Month, 2 - Year, 3 - Decade
      showDaysOfWeek: true,
      showOnClick: true,
      showOnFocus: true,
      startView: 0, // 0 - Days 1 - Month, 2 - Year, 3 - Decade
      title: '',
      todayButton: false,
      todayButtonMode: 0, // 0 - Focus , 1 - Select
      todayHighlight: true,
      updateOnBlur: true,
      weekNumbers: 0, // 0 – None, 1 – ISO 8601, 2 – Western traditional, 3 – Middle Eastern, 4 – Guess from weekStart
      weekStart: 1,
  }
<#-- The instance is also exposed on the field: document.getElementById( idField ).datepicker -->
<#if !range>
  const elem${idField} = document.querySelector('#${idField?js_string?no_esc}')
  const dtOptions${idField} = setDatePickerOptions( themeOptions, customOptions, defaultOptions )
  let datepicker${idField} = new themeDatepicker( elem${idField}, dtOptions${idField} );
<#else>
  const dtRangeDefaultOptions = {
    title: '',
    format: showFormat,
    dateDelimiter: '|',
    language: <#noparse>`${navigator.language.split('-')[0]}`</#noparse>,
    dataFormat: dataFormat,
    daysOfWeekDisabled: [],
    buttonClass: 'btn',
    nextArrow: '${customArrows[1]?js_string?no_esc}',
    prevArrow: '${customArrows[0]?js_string?no_esc}',
    defaultViewDate: 'today',
    todayButton: false,
    clearButton: true,
    pickLevel: 0,
    startView: 0,
    todayHighlight: true,
    minDate: null,
    maxDate: null,
    weekNumbers: 0,
    weekStart: 1,
  }

  const dtRangeOptions${rangeIdWrapper} = setDatePickerOptions( themeOptions, customOptions, dtRangeDefaultOptions );
  dtRangeOptions${rangeIdWrapper}.labelRangeError = '${(rangeErrorMsg?has_content)?then(rangeErrorMsg, i18n('portal.theme.error.dateRangeEndBeforeStart'))?js_string?no_esc}';
  if ( customOptions.hasOwnProperty('allowSameDay') ) dtRangeOptions${rangeIdWrapper}.allowSameDay = customOptions.allowSameDay;
  const elDtPickerWrapper${rangeIdWrapper} = document.getElementById( '${rangeIdWrapper?js_string?no_esc}' );
  const rangepicker${rangeIdWrapper} = new DateRangePickerA11y( elDtPickerWrapper${rangeIdWrapper}, dtRangeOptions${rangeIdWrapper} );
  elDtPickerWrapper${rangeIdWrapper}.rangepicker = rangepicker${rangeIdWrapper};
</#if>
});
</script>
</#macro>