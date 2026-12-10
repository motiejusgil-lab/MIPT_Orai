/* Leaflet 1.9.4 is bundled; only visible OpenStreetMap tiles use the network. */
'use strict';
const map = L.map('map', {preferCanvas:true,zoomControl:true}).setView([55.17,23.88],7);
const tiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
  minZoom:5,maxZoom:18,attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a>',keepBuffer:1
}).addTo(map);
let tileErrorSent=false;
tiles.on('tileerror',()=>{if(!tileErrorSent){tileErrorSent=true;window.location.href='https://app.mipt.local/tile-error';}});
const points=L.layerGroup().addTo(map);
let lastSignature='';
window.showPlaces=function(places){
  const signature=places.map(p=>p.code).join(',');
  if(signature===lastSignature)return;
  lastSignature=signature;points.clearLayers();
  const bounds=[];
  places.forEach(place=>{
    const label=document.createElement('span');
    label.textContent=place.name;
    L.circleMarker([place.lat,place.lon],{radius:5,weight:1.3,color:'#fff',fillColor:'#087e8b',fillOpacity:.85})
      .bindTooltip(label,{direction:'top'})
      .on('click',()=>{window.location.href='https://app.mipt.local/select?code='+encodeURIComponent(place.code);})
      .addTo(points);
    bounds.push([place.lat,place.lon]);
  });
  if(bounds.length>0&&bounds.length<=150)map.fitBounds(bounds,{padding:[28,28],maxZoom:12});
  else if(bounds.length>150)map.setView([55.17,23.88],7);
};
window.addEventListener('resize',()=>map.invalidateSize());
