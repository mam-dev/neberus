import svelte from 'rollup-plugin-svelte';
import commonjs from '@rollup/plugin-commonjs';
import resolve from '@rollup/plugin-node-resolve';
import livereload from 'rollup-plugin-livereload';
import terser from '@rollup/plugin-terser';
import css from 'rollup-plugin-css-only';
import {spawn} from 'node:child_process';

const production = !process.env.ROLLUP_WATCH;

export function warningFilter(warning) {
	// These APIs remain supported while the components intentionally use legacy mode.
	return !['legacy_mode_deprecated', 'event_directive_deprecated', 'action_deprecated'].includes(warning.code);
}

function serve() {
	let server;

	function toExit() {
		if (server) server.kill();
	}

	return {
		writeBundle() {
			if (server) return;
			server = spawn(process.platform === 'win32' ? 'npm.cmd' : 'npm', ['run', 'start', '--', '--dev'], {
				stdio: ['ignore', 'inherit', 'inherit'],
				shell: process.platform === 'win32'
			});

			process.on('SIGTERM', toExit);
			process.on('exit', toExit);
		}
	};
}

export default {
	input: 'src/main.js',
	output: {
		sourcemap: true,
		format: 'iife',
		name: 'app',
		file: 'public/build/bundle.js'
	},
	plugins: [
		svelte({
			compilerOptions: {
				// enable run-time checks when not in production
				dev: !production,
				warningFilter
			}
		}),
		// we'll extract any component CSS out into
		// a separate file - better for performance
		css({ output: 'bundle.css' }),

		// If you have external dependencies installed from
		// npm, you'll most likely need these plugins. In
		// some cases you'll need additional configuration -
		// consult the documentation for details:
		// https://github.com/rollup/plugins/tree/master/packages/commonjs
		resolve({
			browser: true,
			dedupe: ['svelte']
		}),
		commonjs(),

		// In dev mode, call `npm run start` once
		// the bundle has been generated
		!production && serve(),

		// Watch the `public` directory and refresh the
		// browser on changes when not in production
		!production && livereload('public'),

		// If we're building for production (npm run build
		// instead of npm run dev), minify
		production && terser()
	],
	onwarn(warning, warn) {
		// Svelte's runtime and the self-recursive schema component have expected cycles.
		if (warning.code === 'CIRCULAR_DEPENDENCY'
			&& (warning.ids?.every(id => /[\\/]node_modules[\\/]svelte[\\/]/.test(id))
				|| (warning.ids?.length === 2 && warning.ids[0] === warning.ids[1]
					&& /[\\/]BodyParameterRow\.svelte$/.test(warning.ids[0])))) {
			return;
		}
		warn(warning);
	},
	watch: {
		clearScreen: false
	}
};
