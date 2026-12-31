/* All wedding facts and guest information, shared by every design. Edit here and every page updates.
   Travel facts were gathered in December 2026. Check them again before sending guests the link. */
(function () {
  var details = {
    one: 'Phillip',
    two: 'Niamh',
    date: 'Saturday, April 8, 2028',
    venue: 'Adare Manor',
    town: 'Adare, County Limerick, Ireland'
  };
  details.initials = details.one.charAt(0) + '&' + details.two.charAt(0);

  var guide = {
    manor: [
      { name: 'The house', text: 'Adare Manor is a neo-Gothic house built between 1832 and 1862 for the Earls of Dunraven. Today it is a hotel on an estate of 840 acres beside the village of Adare.', url: 'https://www.adaremanor.com/', link: 'Adare Manor website' },
      { name: 'Visiting the grounds', text: 'The estate is private. If you are not staying there, you generally need a restaurant reservation to get in outside the wedding itself.' },
      { name: 'Dress code', meta: 'Black tie optional', text: 'Tuxedos or dark suits, and floor-length or elegant cocktail dresses. Part of the day is on grass, so choose shoes that suit it. April evenings are cool, so bring a wrap or jacket.' },
      { name: 'The day before', meta: 'Welcome drinks, early evening', text: 'An informal gathering for everyone who has arrived. Come as you are, with a layer for the evening.' },
      { name: 'Wedding day', meta: 'Ceremony in the afternoon', text: 'Ceremony at about 4 pm, then drinks, dinner and dancing into the night. The exact times will be posted here.' },
      { name: 'The day after', meta: 'Farewell brunch, late morning', text: 'A relaxed brunch before everyone heads home or on to see more of Ireland.' },
      { name: 'Gifts', meta: 'No registry yet', text: 'Your being there is what matters most. If you would like to give something, we will post a registry or other details here.' }
    ],
    travel: [
      { name: 'Fly into Shannon', meta: 'About 30 minutes to Adare by road', text: 'Shannon is the closest major airport and the easiest choice, with flights from the United States, Britain and Europe. You also clear US immigration there before flying home.', url: 'https://adarevillage.com/about/getting-hereby-plane-bus-and-car', link: 'Getting to Adare' },
      { name: 'Or fly into Dublin', meta: 'About 3 hours by road', text: 'Dublin has more flights and often lower fares. Flightlink runs a direct coach to Adare, or you can drive. Check timetables when you book.' },
      { name: 'From Limerick city', meta: '18 km, about 20 minutes', text: 'Buses run from Colbert Station in Limerick to Adare.' },
      { name: 'Taxis and Uber', meta: 'Book ahead', text: 'Uber runs in Limerick city, but cars are scarce in a village like Adare, so do not count on it. Local taxis work well if you book ahead, and the hotels can arrange them. Ask your hotel about the shuttle and about a ride home after the wedding.' },
      { name: 'Driving', meta: 'Keep left', text: 'Traffic drives on the left and most rental cars are manual, so reserve an automatic early if you need one.' }
    ],
    stay: [
      { name: 'Adare Manor', meta: 'On the estate', text: 'The five-star hotel where the wedding is held.', url: 'https://www.adaremanor.com/', link: 'Visit website' },
      { name: 'The Dunraven', meta: 'Adare village', text: 'A family-run four-star hotel with a restaurant and spa.', url: 'https://www.dunravenhotel.com/', link: 'Visit website' },
      { name: "Fitzgerald's Woodlands House", meta: 'Just outside the village', text: 'A four-star, family-owned hotel with a spa and indoor pool.', url: 'https://www.woodlands-hotel.ie/', link: 'Visit website' },
      { name: 'Adare Country House', meta: 'A short walk from the village centre', text: 'A smaller country-house guesthouse.' },
      { name: 'Limerick city', meta: 'About 20 minutes away', text: 'The widest choice of rooms and prices, if Adare is full.' }
    ],
    adare: [
      { name: 'Walk the village', meta: 'Heritage trail', text: 'Thatched cottages, old abbeys and a fourteen-arch bridge over the River Maigue.', url: 'https://www.limerick.ie/discover/eat-see-do/tours/self-guided-tours/adare-heritage-trail', link: 'Heritage trail' },
      { name: 'Desmond Castle', meta: 'Tours June to September', text: 'A riverside ruin. Tours only run in summer, so in April you can see it from outside.' },
      { name: 'Coffee and a stroll', meta: 'Town park and river walk', text: 'Stop at Café Lógr in the town park, then follow the river.' }
    ],
    limerick: [
      { name: "King John's Castle", meta: "King's Island", text: 'An 800-year-old castle on the Shannon with exhibits on medieval life and sieges.' },
      { name: 'The Hunt Museum', meta: 'City centre', text: 'Art and antiquities in an 18th-century Custom House, including work by Picasso, Renoir and Jack B. Yeats.' },
      { name: 'Georgian Quarter', meta: "People's Park", text: "Georgian streets, the Victorian People's Park and the city art gallery next to it." },
      { name: "St Mary's Cathedral", meta: "King's Island", text: 'The oldest building in the city still in use.', url: 'https://www.ireland.com/en-us/destinations/republic-of-ireland/limerick/limerick-city', link: 'More on Limerick city' }
    ],
    beyond: [
      { name: 'Bunratty Castle and Folk Park', meta: 'County Clare', text: 'A restored castle with a recreated village around it.' },
      { name: 'Cliffs of Moher and the Burren', meta: 'County Clare', text: 'Atlantic sea cliffs and a bare limestone landscape. Allow a full day.' },
      { name: 'Killarney and the Ring of Kerry', meta: 'Just over an hour to Killarney', text: 'Lakes and mountains, then a 179 km scenic loop.' },
      { name: 'Galway', meta: 'About an hour and a half', text: 'A lively city on the west coast.' },
      { name: 'Cork and Blarney', meta: 'About an hour and a half to Cork', text: "Ireland's second city, with Blarney Castle close by." }
    ],
    know: [
      { name: 'Passports and visas', meta: 'For US citizens', text: 'Bring a passport valid for your whole stay. No visa is needed for visits of up to 90 days. Other nationalities should check their own rules.', url: 'https://travel.state.gov/content/travel/en/international-travel/International-Travel-Country-Information-Pages/Ireland.html', link: 'US State Department advice' },
      { name: 'Cash or card', meta: 'Euro. Cards are fine nearly everywhere', text: 'Visa and Mastercard are accepted almost everywhere, with tap-to-pay up to \u20ac50. American Express is less common. Carry about \u20ac50 in cash for small pubs, taxis and tips, and use an ATM in town if you run low. Tell your bank you are travelling.' },
      { name: 'Power', meta: 'Type G, 230 V', text: 'Bring a three-pin adapter, the same as in Britain.' },
      { name: 'Weather', meta: 'Changeable', text: 'Pack layers, a waterproof and shoes that can handle wet grass.' }
    ]
  };

  function add(parent, tag, text, className) {
    var el = document.createElement(tag);
    if (text) el.textContent = text;
    if (className) el.className = className;
    parent.appendChild(el);
    return el;
  }

  document.querySelectorAll('[data-w]').forEach(function (el) {
    var value = details[el.getAttribute('data-w')];
    if (value) el.textContent = value;
  });

  document.querySelectorAll('[data-guide]').forEach(function (box) {
    (guide[box.getAttribute('data-guide')] || []).forEach(function (item) {
      var entry = add(box, 'article', '', 'entry');
      add(entry, 'h3', item.name);
      if (item.meta) add(entry, 'p', item.meta, 'meta');
      add(entry, 'p', item.text);
      if (item.url) add(entry, 'a', item.link).href = item.url;
    });
  });
})();
