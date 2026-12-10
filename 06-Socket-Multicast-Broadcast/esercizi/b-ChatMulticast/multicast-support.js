/**
 * Nome dell'Esempio: multicast-support.js (utility condivisa Node.js)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Equivalente Node.js di MulticastSupport.java: validare il gruppo e scegliere
 * l'IPv4 della scheda locale da usare per join (addMembership) e invio (setMulticastInterface).
 *
 * Spiegazione:
 * 1. group() accetta solo gruppi IPv4 da 224.0.0.1 a 239.255.255.255.
 * 2. chooseInterface() usa, in ordine: MULTICAST_IFACE; l'IP locale della route predefinita
 *    (connect UDP verso 192.0.2.1, che non spedisce pacchetti); la prima scheda IPv4 non interna.
 * 3. In Node.js l'interfaccia si indica con il suo indirizzo IPv4, non con il nome.
 *
 * Nessuna dipendenza npm: usa solo i moduli integrati node:dgram, node:net e node:os.
 *
 * @author Socket Programming Course
 * @version 1.0
 */
'use strict';
const dgram = require('node:dgram');
const net = require('node:net');
const os = require('node:os');

// Valida un gruppo multicast IPv4 (primo ottetto fra 224 e 239).
function group(text = '239.255.0.1') {
    const first = Number(text.split('.')[0]);
    if (!net.isIPv4(text) || first < 224 || first > 239 || text === '224.0.0.0')
        throw new Error('Richiesto un gruppo multicast IPv4 valido: ' + text);
    return text;
}

// Converte un parametro numerico applicando il valore predefinito solo se manca.
function integer(text, fallback, min, max, name) {
    const value = Number(text ?? fallback);
    if (!Number.isInteger(value) || value < min || value > max) throw new Error(`${name}: ${min}..${max}`);
    return value;
}

// Restituisce (tramite Promise) l'IPv4 della scheda da usare.
function chooseInterface() {
    const selected = process.env.MULTICAST_IFACE;
    if (selected) {
        if (!net.isIPv4(selected)) return Promise.reject(new Error('MULTICAST_IFACE deve contenere un IPv4'));
        return Promise.resolve(selected);
    }
    return new Promise(resolve => {
        const probe = dgram.createSocket('udp4');
        const fallback = () => {
            // Prima scheda IPv4 non interna (non loopback).
            for (const list of Object.values(os.networkInterfaces()))
                for (const a of list) if (a.family === 'IPv4' && !a.internal) return a.address;
            return '127.0.0.1';
        };
        probe.on('error', () => { probe.close(); resolve(fallback()); });
        // connect su UDP non invia nulla: chiede al sistema quale IP locale userebbe.
        probe.connect(9, '192.0.2.1', () => {
            const local = probe.address().address;
            probe.close();
            resolve(local && local !== '0.0.0.0' ? local : fallback());
        });
    });
}

module.exports = {group, integer, chooseInterface};
