/* Sample details shared by all three designs. Edit here and every page updates. */
(function () {
  var details = {
    one: 'Phillip',
    two: 'Alex',
    date: 'Saturday, October 16, 2027',
    shortDate: 'October 16, 2027',
    venue: 'Larkspur Farm',
    town: 'Hudson Valley, New York',
    rsvpBy: 'August 15, 2027',
    day: '2027-10-16' /* used by the countdown */
  };
  details.initials = details.one.charAt(0) + '&' + details.two.charAt(0);
  window.weddingDay = details.day;

  document.querySelectorAll('[data-w]').forEach(function (el) {
    var value = details[el.getAttribute('data-w')];
    if (value) el.textContent = value;
  });

  /* The RSVP forms are for show: nothing is stored or sent. */
  document.querySelectorAll('form[data-preview]').forEach(function (form) {
    form.addEventListener('submit', function (event) {
      event.preventDefault();
      var note = form.querySelector('[role="status"]');
      note.textContent = 'This is a design preview, so your reply was not sent or saved.';
    });
  });
})();
