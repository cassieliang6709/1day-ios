import { renderToStaticMarkup } from 'react-dom/server';
import { App, metadata } from './App.jsx';
export { metadata };
export function render(pathname) { return renderToStaticMarkup(<App pathname={pathname} />); }
