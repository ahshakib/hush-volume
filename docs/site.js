const wave = document.querySelector('.wave');
for(let i=0; i<67; i++){
  const bar = document.createElement('i');
  const amplitude = Math.abs(Math.sin(i*.196)*Math.cos(i*.38));
  bar.style.height = (4 + 69*amplitude + 14*Math.sin(i*.65)**2)+'%';
  wave.appendChild(bar);
}
const slider = document.querySelector('.meter input');
function adjust(step) {
  slider.value = Number(slider.value)+step;
  slider.style.setProperty('--v',slider.value+'%');
  document.querySelector('output').textContent = slider.value+'%';
}
slider.addEventListener('input',()=>adjust(0));
document.querySelectorAll('[data-step]').forEach(button=>{
  button.addEventListener('click',()=>adjust(Number(button.dataset.step)));
});
const tabs = document.querySelectorAll('[data-page]');
const preview = document.querySelector('.preview');
tabs.forEach(button=>button.addEventListener('click',()=>{
  tabs.forEach(other=>other.setAttribute('aria-pressed',String(button===other)));
  const image = preview.querySelector('img');
  image.src = preview.href = button.dataset.page+'.png';
  image.alt = button.dataset.page==='controls' ? 'Media controls and handle appearance settings' : 'Tap size, sensitivity, hold speed, lock screen and system status';
}));
const menu = document.querySelector('.menu');
const nav = document.querySelector('nav');
function showMenu(open){
  menu.setAttribute('aria-expanded',String(open));
  nav.classList.toggle('open',open);
}
menu.addEventListener('click',()=>showMenu(!nav.classList.contains('open')));
document.addEventListener('click',event=>{
  if(!menu.contains(event.target)) showMenu(false);
});
document.addEventListener('keydown',event=>{
  if(event.key==='Escape' && nav.classList.contains('open')) {
    showMenu(false);
    menu.focus();
  }
});
