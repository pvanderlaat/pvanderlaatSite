/* Photos used by the designs. To swap one, change its link here.
   "album" holds links from our shared Google Photos album. The size is added after "=". */
(function () {
  var G = 'https://lh3.googleusercontent.com/pw/';
  var album = [
    'AP1GczN7-p1_VFbJBwjh3xDO1Pj0Dz2a5hBvCOLAmE3_sf5lMaT_hHT8eBWIGnfwSLxjTCYG6xnF2Y9S-CThZvW-N2Xql22bRIq0gzS8yJLg3ZQLfIUaNbJf',
    'AP1GczOdsufiJoLksRYGlRRqASSRd1r9GWjEIl06DBtrw-Na4KUc_Xp-rinFvBdFJdc66Dlg6YVrzuOA2jx0Hj4802Sc46E2gI0zB1kk5HUNJl8nx4ZZ85WZ',
    'AP1GczNvwSj5ygJfnzcGrIQVyb4KXilDCpKLtw7hxgWIHZ7FyaGN23NSCUPY9caAmLH-saRrvzLMU3g9qkk959sw81xYpg224RdAfstlQYdha0vGduWbbUU3',
    'AP1GczNO0aHJaq7y-oambynL1g-L74zIVE92bCFb_3lq8LfwmejxQGXDXVKwLgGYBtzHDsiPCpNHrB7CV4f2SUaWtjRF_6OEJfAqkjAMOKLWxh1pxFeRQDn7',
    'AP1GczMkk8rxqhJvlev2DXiapsgkqgeRNuXLrxlFXG6zDfJlVFB6YZUqwZTc8UKBwGhsAeQ8n1MsY19bUQky0eridFDVhvwF9l4Z8PHIHT7N3ldThDdyYRV4',
    'AP1GczNZNwXMvPajpUNYy2Pos7MNWeFJJrV9Jl674XB6Q6VhDLSQXubI_Z88ctaGiFp6Qr7uWVSOeEVAJARB8EEHNDB-0KKXOqkulKD_MW9v-M76IXDSUv_9',
    'AP1GczNK_C6hfdsqmKKQv5rECb7FjI2YMHgM6IZkdAUePkoHSMAIX78ANBoicR_B7uLxDTrMbZbrs8roy2ZK4qZrUYopACGIZPpwLXnfLCgVzvw9ZAJdUySp',
    'AP1GczMsgYHT2JN4wRYX0hPshUOwXHRxJR77zO0rUIe0Rsqw9hhgntL8nWIOCEJrRsG-LfGkcwWh0VaxfdKvKgNz7sfMxEAeLpOx_TRJs4clsWzhvaX1TiJj',
    'AP1GczPVGJ58H0mGXN9sjeW-uyP8KqmbBdT0oFMUjUppyBNe64-g9AJy1pGk4c5vpVWZZzQrW_BjZMUolg5LbTpL38FCG3w5CovVnOKGcjko7MqvAu-nILMH',
    'AP1GczPsbe1D4ccz5c7pWDca1znzg1jCJGGtZ6mbHQKKNtHulxOYP_53Gj6xhP5bpVkeG39BNz4AYHh7WxwW9ZA0VlwDtYUov9Jt50VCO5360vjhNgVaA2l1',
    'AP1GczPftDaXe28EqdcL5Ou-3W4KK6PBbcT_KmbDfJxXzOlSHCeHmQLupfgVCzXs2oakYO4HIMONdrUsjkcoBJygl9n9OAG55NOySh2jGuTcSiHnaM98uYpi',
    'AP1GczMGcQEh83E_28gxtNXWBDbeW7VhMqueyXI-CAJ1A9Yc7HnlgKFTBMvRdtu-19xDO1S8nDcUOgXLRAwuZowcVDCA7tLWXcCBNpLqyEhFryNk7IXedQRA',
    'AP1GczMl5GUjAFtRNG_TWdt4fYcBCeH2RaM_nTcLXjFJQIjUjM80Yc6jO7Ui1SDVRb4djb7ll3cdoNFEN8xBv1xYAepSAyVw-OgjmMFCUs-QItNpI6wKAo5a'
  ];

  var estate = {
    house: { src: 'https://s0.geograph.org.uk/geophotos/03/03/61/3036186_495d0578.jpg', alt: 'Adare Manor', by: 'Mike Searle', page: 'https://www.geograph.org.uk/photo/3036186' },
    village: { src: 'https://s0.geograph.org.uk/geophotos/03/06/60/3066073_ec0ef712.jpg', alt: 'Thatched cottages on Main Street, Adare', by: 'Joseph Mischyshyn', page: 'https://www.geograph.org.uk/photo/3066073' },
    grounds: { src: 'https://s0.geograph.org.uk/geophotos/06/29/74/6297405_de8f85ea.jpg', alt: 'The golf course at Adare Manor', by: 'David Dixon', page: 'https://www.geograph.org.uk/photo/6297405' }
  };

  function load(img, src) {
    img.referrerPolicy = 'no-referrer';
    img.onerror = function () { img.classList.add('missing'); img.removeAttribute('src'); };
    img.src = src;
  }
  function albumSrc(i, width) { return G + album[i % album.length] + '=w' + width; }

  document.querySelectorAll('img[data-album]').forEach(function (img) {
    var i = Number(img.getAttribute('data-album'));
    if (!img.alt) img.alt = 'Phillip and Niamh';
    load(img, albumSrc(i, img.getAttribute('data-width') || 900));
  });

  document.querySelectorAll('img[data-estate]').forEach(function (img) {
    var photo = estate[img.getAttribute('data-estate')];
    img.alt = photo.alt;
    load(img, photo.src);
  });

  /* Credit the openly licensed photos shown on this page (required by their licence). */
  document.querySelectorAll('[data-credits]').forEach(function (box) {
    var seen = {};
    document.querySelectorAll('img[data-estate]').forEach(function (img) { seen[img.getAttribute('data-estate')] = true; });
    Object.keys(seen).forEach(function (key) {
      var photo = estate[key];
      var link = document.createElement('a');
      link.href = photo.page;
      link.textContent = photo.alt + ' photo by ' + photo.by;
      box.appendChild(link);
      box.appendChild(document.createTextNode(', '));
    });
    if (box.lastChild) box.removeChild(box.lastChild);
    var licence = document.createElement('a');
    licence.href = 'https://creativecommons.org/licenses/by-sa/2.0/';
    licence.textContent = 'CC BY-SA 2.0';
    box.appendChild(document.createTextNode(' (cropped in places, '));
    box.appendChild(licence);
    box.appendChild(document.createTextNode(')'));
  });

  /* A grid of the album photos; tapping one shows it uncropped. */
  document.querySelectorAll('[data-gallery]').forEach(function (grid) {
    var viewer = document.createElement('dialog');
    var big = document.createElement('img');
    var close = document.createElement('button');
    big.alt = 'Phillip and Niamh';
    close.type = 'button';
    close.textContent = 'Close';
    close.onclick = function () { viewer.close(); };
    viewer.append(close, big);
    document.body.appendChild(viewer);
    album.forEach(function (_, i) {
      var button = document.createElement('button');
      var img = document.createElement('img');
      button.type = 'button';
      button.setAttribute('aria-label', 'View photo ' + (i + 1));
      img.alt = '';
      img.loading = 'lazy';
      load(img, albumSrc(i, 700));
      button.appendChild(img);
      button.onclick = function () { load(big, albumSrc(i, 1800)); viewer.showModal(); };
      grid.appendChild(button);
    });
  });
})();
