/**
 * Accessible DateRangePicker
 * Connects two themeDatepickerA11y instances into a coordinated date range.
 *
 * Depends on theme-datepicker-a11y.js (must be loaded first).
 *
 * Accessibility features:
 * - Wrapper uses role="group" with aria-label for range context
 * - Live region announces constraint changes to screen readers
 * - Start selection constrains end picker minDate (and vice-versa), from the
 *   initial values on and for dates typed on the keyboard too
 * - An end date typed before the start date raises an error on the end field
 *   (through the validation patch of initThemeDatePicker.ftl)
 * - Range cells receive .in-range / .range-start / .range-end for visual feedback
 * - Full keyboard navigation inherited from DatepickerDialog
 *
 * Usage:
 *   const rangepicker = new DateRangePickerA11y(
 *     document.getElementById('myRange'),
 *     { format: 'dd/mm/yyyy', weekStart: 1 }
 *   );
 *
 * Two fields that already carry their own datepicker (two cInputDate):
 *   DateRangePickerA11y.link('dateStart', 'dateEnd', { labelRangeError: '…' });
 */
(function (root) {
  'use strict';

  /* ------------------------------------------------------------------ */
  /*  Helpers (self-contained – no dependency on datepicker internals)   */
  /* ------------------------------------------------------------------ */

  /** Day-level date comparison */
  function sameDay(a, b) {
    return (
      a && b &&
      a.getFullYear() === b.getFullYear() &&
      a.getMonth() === b.getMonth() &&
      a.getDate() === b.getDate()
    );
  }

  /** Normalise a Date to midnight for safe comparisons */
  function midnight(d) {
    if (!d) return null;
    if (!(d instanceof Date)) d = new Date(d);
    if (isNaN(d.getTime())) return null;
    return new Date(d.getFullYear(), d.getMonth(), d.getDate());
  }

  /** Earliest / latest of two optional dates (null = no bound) */
  function minOf(a, b) { return !a ? b : (!b ? a : (a < b ? a : b)); }
  function maxOf(a, b) { return !a ? b : (!b ? a : (a > b ? a : b)); }

  /* ------------------------------------------------------------------ */
  /*  DateRangePickerA11y                                               */
  /* ------------------------------------------------------------------ */

  /** Default messages, used when the page gives none (or an empty i18n key) */
  function defaultRangeError(lang, allowSameDay) {
    if (lang === 'fr') {
      return allowSameDay
        ? 'La date de fin ne peut pas être antérieure à la date de début.'
        : 'La date de fin doit être postérieure à la date de début.';
    }
    return allowSameDay
      ? 'The end date cannot be earlier than the start date.'
      : 'The end date must be later than the start date.';
  }

  /** The themeDatepickerA11y instance of a field (element or id) */
  function instanceOf(el) {
    if (typeof el === 'string') el = document.getElementById(el);
    return el && el.datepicker && el.datepicker.datepicker ? el.datepicker : null;
  }

  class DateRangePickerA11y {
    /**
     * @param {HTMLElement|string} wrapperEl  Wrapper containing exactly 2 visible inputs
     * @param {Object}            options     Options forwarded to each themeDatepickerA11y
     *        Extra range-specific keys:
     *          labelRange      {string}  aria-label for the group (default: locale-based)
     *          labelStart      {string}  aria-description for start input
     *          labelEnd        {string}  aria-description for end input
     *          labelRangeError {string}  message shown on the end field when it is
     *                                    typed before the start (default: locale-based)
     *          allowSameDay    {boolean} Allow start === end (default: true)
     */
    constructor(wrapperEl, options) {
      if (typeof wrapperEl === 'string') {
        wrapperEl = document.getElementById(wrapperEl);
      }
      if (!wrapperEl) throw new Error('DateRangePickerA11y: wrapper element not found');

      this.element = wrapperEl;
      this.options = Object.assign({ allowSameDay: true }, options);

      // ---- Collect raw inputs before transformation ----
      const rawInputs = Array.from(
        wrapperEl.querySelectorAll('input:not([type="hidden"])')
      );
      if (rawInputs.length < 2) {
        throw new Error(
          'DateRangePickerA11y: wrapper must contain at least 2 visible <input> elements'
        );
      }

      // ---- ARIA: group role ----
      if (!wrapperEl.getAttribute('role')) {
        wrapperEl.setAttribute('role', 'group');
      }
      const lang = this._lang();
      const rangeLabelDefault = lang === 'fr' ? 'Plage de dates' : 'Date range';
      wrapperEl.setAttribute(
        'aria-label',
        this.options.labelRange || wrapperEl.getAttribute('aria-label') || rangeLabelDefault
      );

      // ---- Live region for constraint announcements ----
      this.liveRegion = this._createLiveRegion(wrapperEl);

      // ---- Create individual datepickers ----
      var pickerOpts = Object.assign({}, this.options);
      // Remove range-specific keys before forwarding
      ['labelRange', 'labelStart', 'labelEnd', 'labelRangeError', 'allowSameDay'].forEach(function (k) {
        delete pickerOpts[k];
      });

      this.datepickers = [
        new root.themeDatepickerA11y(rawInputs[0], Object.assign({}, pickerOpts)),
        new root.themeDatepickerA11y(rawInputs[1], Object.assign({}, pickerOpts))
      ];

      // Expose display inputs (the visible clones created by themeDatepickerA11y)
      this.inputs = [this.datepickers[0].element, this.datepickers[1].element];

      // ---- ARIA: describe each input's role in the range ----
      this._addDescription(this.inputs[0], this.options.labelStart || (lang === 'fr' ? 'Date de début' : 'Start date'));
      this._addDescription(this.inputs[1], this.options.labelEnd   || (lang === 'fr' ? 'Date de fin'   : 'End date'));

      this._wire();
    }

    /**
     * Link two date fields that already carry their own datepicker (two
     * cInputDate fields, anywhere in the page): each calendar is bounded by
     * the other, and an end date typed before the start date raises an error
     * on the end field (aria-invalid, aria-describedby) and blocks the form.
     * Linking the same pair twice returns the existing link.
     *
     * @param {HTMLElement|string} startEl  Start field (element or id)
     * @param {HTMLElement|string} endEl    End field (element or id)
     * @param {Object}  [options]           labelRangeError, allowSameDay, language
     * @return {DateRangePickerA11y|null}   null when a field has no datepicker
     */
    static link(startEl, endEl, options) {
      const start = instanceOf(startEl);
      const end = instanceOf(endEl);
      if (!start || !end) {
        console.warn('DateRangePickerA11y.link: field without datepicker', startEl, endEl);
        return null;
      }
      if (start._range && start._range === end._range) {
        start._range._mergeOptions(options);
        return start._range;
      }
      const range = Object.create(DateRangePickerA11y.prototype);
      range.element = null;
      range.options = Object.assign({ allowSameDay: true }, options);
      range.datepickers = [start, end];
      range.inputs = [start.element, end.element];
      const group = end.element.closest('.input-group') || end.element;
      range.liveRegion = range._createLiveRegion(group.parentNode);
      range._wire();
      return range;
    }

    /* ---------------------------------------------------------------- */
    /*  Wiring shared by the wrapper and the link modes                 */
    /* ---------------------------------------------------------------- */

    _wire() {
      this.datepickers[0]._range = this;
      this.datepickers[1]._range = this;

      // Tag each input with its role in the range so it can be targeted in CSS/JS
      this.inputs[0].classList.add('dt-range-start');
      this.inputs[1].classList.add('dt-range-end');

      // Bounds given at init (e.g. no date before today) stay in force:
      // the other field only narrows them
      const o0 = this.datepickers[0].datepicker.options;
      const o1 = this.datepickers[1].datepicker.options;
      this._baseBounds = [
        { min: midnight(o0.minDate), max: midnight(o0.maxDate) },
        { min: midnight(o1.minDate), max: midnight(o1.maxDate) }
      ];

      this._setupSync();
      this._setupValidation();
      this._setupRangeHighlight();
      this._applyBounds();
    }

    _mergeOptions(options) {
      if (!options) return;
      Object.keys(options).forEach((k) => {
        if (options[k] !== '' && options[k] != null) this.options[k] = options[k];
      });
      this._applyBounds();
    }

    _lang() {
      return this.options.language || navigator.language.split('-')[0];
    }

    _createLiveRegion(parent) {
      const lr = document.createElement('div');
      lr.className = 'visually-hidden';
      lr.setAttribute('aria-live', 'polite');
      lr.setAttribute('aria-atomic', 'true');
      parent.appendChild(lr);
      return lr;
    }

    /* ---------------------------------------------------------------- */
    /*  ARIA helpers                                                    */
    /* ---------------------------------------------------------------- */

    /** Add an aria-description (or aria-describedby with hidden span) */
    _addDescription(inputEl, text) {
      // Prefer aria-description (ARIA 1.3) with describedby fallback
      var descId = inputEl.id + '_rangedesc';
      var span = document.createElement('span');
      span.id = descId;
      span.className = 'visually-hidden';
      span.textContent = text;
      inputEl.parentNode.appendChild(span);

      var existing = inputEl.getAttribute('aria-describedby');
      inputEl.setAttribute(
        'aria-describedby',
        existing ? existing + ' ' + descId : descId
      );
    }

    /** Announce a message via the live region */
    _announce(msg) {
      var lr = this.liveRegion;
      lr.textContent = '';
      if (msg) {
        setTimeout(function () { lr.textContent = msg; }, 150);
      }
    }

    /* ---------------------------------------------------------------- */
    /*  Bounds: each calendar is limited by the other field's date      */
    /* ---------------------------------------------------------------- */

    _applyBounds() {
      const s = midnight(this.datepickers[0].datepicker.selectedDate);
      const e = midnight(this.datepickers[1].datepicker.selectedDate);
      const b0 = this._baseBounds[0];
      const b1 = this._baseBounds[1];
      let endMin = s;
      if (endMin && !this.options.allowSameDay) {
        endMin = new Date(endMin.getFullYear(), endMin.getMonth(), endMin.getDate() + 1);
      }
      let startMax = e;
      if (startMax && !this.options.allowSameDay) {
        startMax = new Date(startMax.getFullYear(), startMax.getMonth(), startMax.getDate() - 1);
      }
      this._setBounds(this.datepickers[0].datepicker, b0.min, minOf(b0.max, startMax));
      this._setBounds(this.datepickers[1].datepicker, maxOf(b1.min, endMin), b1.max);
    }

    _setBounds(dialog, min, max) {
      if (typeof dialog.setOptions === 'function') {
        dialog.setOptions({ minDate: min, maxDate: max });
      } else {
        dialog.options.minDate = min;
        dialog.options.maxDate = max;
        if (dialog.isOpen) dialog._updateGrid();
      }
    }

    /** End date typed before the start date: message, or null */
    _endError(endDate) {
      const s = midnight(this.datepickers[0].datepicker.selectedDate);
      const e = midnight(endDate);
      if (!s || !e) return null;
      const ok = this.options.allowSameDay ? e >= s : e > s;
      if (ok) return null;
      return this.options.labelRangeError || defaultRangeError(this._lang(), this.options.allowSameDay);
    }

    /* ---------------------------------------------------------------- */
    /*  Synchronisation between start / end pickers                    */
    /* ---------------------------------------------------------------- */

    _setupSync() {
      var self = this;

      // --- A date picked in a calendar (or set by code) ---
      [0, 1].forEach(function (i) {
        self.inputs[i].addEventListener('changeDate', function (e) {
          var date = e.detail.date;
          var other = self.datepickers[1 - i];

          // Clear the other date if it violates the new constraint
          // (only possible through setDate: the calendars are bounded)
          if (date && other.datepicker.selectedDate) {
            var a = midnight(i === 0 ? date : other.datepicker.selectedDate);
            var b = midnight(i === 0 ? other.datepicker.selectedDate : date);
            var ok = self.options.allowSameDay ? b >= a : b > a;
            if (!ok) other.setDate(null);
          }
          self._applyBounds();
          if (i === 0) self._revalidateEnd();

          // Screen reader announcement
          if (date) {
            var formatted = date.toLocaleDateString(self.options.language || navigator.language);
            var fr = self._lang() === 'fr';
            self._announce(i === 0
              ? (fr ? 'Date de début sélectionnée : ' : 'Start date selected: ') + formatted
              : (fr ? 'Date de fin sélectionnée : ' : 'End date selected: ') + formatted);
          }

          // Dispatch a synthetic range event on the wrapper (or the end field)
          (self.element || self.inputs[1]).dispatchEvent(new CustomEvent('rangeDateChange', {
            bubbles: true,
            detail: { dates: self.getDates(), origin: i === 0 ? 'start' : 'end' }
          }));
        });

        // --- A date typed on the keyboard: themeDatepickerA11y has already
        // synced selectedDate (null while the text is not a valid date) ---
        self.inputs[i].addEventListener('input', function () {
          self._applyBounds();
          if (i === 0) self._revalidateEnd();
        });
      });
    }

    /* ---------------------------------------------------------------- */
    /*  Keyboard entry: an end date before the start date is an error   */
    /* ---------------------------------------------------------------- */

    _setupValidation() {
      var self = this;
      var endDialog = this.datepickers[1].datepicker;
      if (!endDialog.validators) endDialog.validators = [];
      // Read by the validation patch of initThemeDatePicker.ftl (blur, typing,
      // submit): it shows the message with aria-invalid / aria-describedby
      endDialog.validators.push(function (date) { return self._endError(date); });
    }

    /** The start changed: check the end again if it holds a value */
    _revalidateEnd() {
      var endDialog = this.datepickers[1].datepicker;
      if (!this.inputs[1].value || typeof endDialog._dpValidate !== 'function') return;
      var wasInvalid = this.inputs[1].getAttribute('aria-invalid') === 'true';
      if (!endDialog._dpValidate() && !wasInvalid) {
        // The error appears on a field the user is not in: say it
        this._announce(this._endError(endDialog.selectedDate));
      }
    }

    /* ---------------------------------------------------------------- */
    /*  Range visual highlight on grid cells                           */
    /* ---------------------------------------------------------------- */

    _setupRangeHighlight() {
      var self = this;
      for (var i = 0; i < 2; i++) {
        var dialog = this.datepickers[i].datepicker;
        var origUpdate = dialog._updateGrid.bind(dialog);
        // Wrap _updateGrid to apply highlight after each render
        dialog._updateGrid = (function (orig, dlg) {
          return function () {
            orig();
            self._applyHighlight(dlg);
          };
        })(origUpdate, dialog);
      }
    }

    _applyHighlight(dialog) {
      var startDate = this.datepickers[0].datepicker.selectedDate;
      var endDate   = this.datepickers[1].datepicker.selectedDate;

      var s = startDate ? midnight(startDate).getTime() : null;
      var e = endDate   ? midnight(endDate).getTime()   : null;

      dialog.cells.forEach(function (cell) {
        cell.classList.remove('range-start', 'range-end', 'in-range');
        if (!cell._date || s === null || e === null || s >= e) return;

        var t = midnight(cell._date).getTime();
        if (t === s)                cell.classList.add('range-start');
        else if (t === e)           cell.classList.add('range-end');
        else if (t > s && t < e)    cell.classList.add('in-range');
      });
    }

    /* ---------------------------------------------------------------- */
    /*  Public API                                                     */
    /* ---------------------------------------------------------------- */

    /**
     * Get the currently selected dates.
     * @param  {string} [fmt]  Optional format string (forwarded to getDate)
     * @return {Array}         [startDate, endDate] – Date objects or formatted strings
     */
    getDates(fmt) {
      return [
        this.datepickers[0].getDate(fmt),
        this.datepickers[1].getDate(fmt)
      ];
    }

    /**
     * Programmatically set both dates.
     * Pass undefined to leave a date unchanged, null to clear it.
     * @param {Date|string|null|undefined} start
     * @param {Date|string|null|undefined} end
     */
    setDates(start, end) {
      if (start !== undefined) this.datepickers[0].setDate(start);
      if (end   !== undefined) this.datepickers[1].setDate(end);
      // Re-apply constraints after programmatic set
      this._applyBounds();
    }

    /** Clean up everything */
    destroy() {
      if (this.element) {
        this.datepickers.forEach(function (dp) { dp.destroy(); });
        this.element.removeAttribute('role');
        this.element.removeAttribute('aria-label');
      } else {
        // Link mode: the fields belong to the page, only drop the link
        var self = this;
        this.datepickers.forEach(function (dp) { if (dp._range === self) delete dp._range; });
      }
      if (this.liveRegion.parentNode) {
        this.liveRegion.parentNode.removeChild(this.liveRegion);
      }
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Export                                                            */
  /* ------------------------------------------------------------------ */
  root.DateRangePickerA11y = DateRangePickerA11y;

  // Backward-compat alias: code calling `new DateRangePicker(...)` will
  // transparently use the accessible version.
  root.DateRangePicker = DateRangePickerA11y;

})(typeof window !== 'undefined' ? window : this);
