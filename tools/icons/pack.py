#!/usr/bin/env python3
"""The menu icons of the pack "SkyGlass Icons Modern" in the hand of symbols.py and duo.py (28.12.2026, asked for: the pack's icons new, as modern as the rest):
round lines on a field of 24, a quiet coloured layer inside, at most one second colour, and a fine dark edge so they also read on light chests. Own drawings.
usage: pack.py [preview.png] [out folder] - writes 512 x 512 into the pack. Needs rsvg-convert and Pillow."""
import re, sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from PIL import Image, ImageChops, ImageFilter
from symbols import B, C, F, ICONS, L, R, S, draw, gear, spark, star, turn, PICK, SWORD, SHIRT, PAW, CHEST, WHEAT
from duo import at, c, poly, ngon, cut, BAG, BUG, CLOCK, COINS, CROWN, CUBE, FLASK, HEARTLINE, PEOPLE, SPROUT, TROPHY

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'src/main/resources/resourcepacks/skyglass_icons_modern/assets/skyglass/textures/item/gui'
M = dict(ICONS)
BLUE, SKY, TEAL, GREEN, LIME, GOLD, ORANGE, RED, PINK, VIOLET, WOOD, STEEL = ('#5aa9ff', '#5cc8ff', '#46d6d0', '#4fd989', '#9fdc58', '#ffc64a', '#ff9d4d', '#ff6b74', '#ff7fb6', '#a98bff', '#dca06a', '#b9c4d4')
WHITE = '#ffffff'

BANK = B('M12 3 21 8.600H3z') + L('M5.800 11.600v5.800M12 11.600v5.800M18.200 11.600v5.800M3.400 20.600h17.200')
HAMMER = turn(-45, B(R(6.5, 3.6, 11, 6, 1.8)) + L('M12 9.6v11', 2.4))
TAG = B('M3.4 4.800v6.400l9 9a2 2 0 0 0 2.800 0l5-5a2 2 0 0 0 0-2.800l-9-9H4.800a1.400 1.400 0 0 0-1.400 1.400z') + F(C(7.800, 7.800, 1.200))
CART = L('M2.600 3.800h2.200l2.600 11.400h10.800') + B('M5.600 6.800h15.200l-2 6.600H7z') + F(C(9, 19.4, 1.5)) + F(C(17, 19.4, 1.5))
COIN = B(C(12, 12, 9)) + L('M14.8 9.200c-.6-1-1.600-1.400-2.800-1.400-1.600 0-2.800.8-2.800 2.100 0 2.900 5.800 1.300 5.800 4.200 0 1.300-1.300 2.100-3 2.100-1.300 0-2.400-.5-3-1.500M12 6.200v1.600M12 16.200v1.600', 1.700)
BOOK = B('M12 6.200C9.600 4.400 6.400 4 3 4.600v13.800c3.400-.6 6.600-.2 9 1.600 2.400-1.800 5.600-2.200 9-1.600V4.600C17.600 4 14.400 4.400 12 6.200z') + L('M12 6.200V20')
BUBBLE = B('M7 4h10a4 4 0 0 1 4 4v5a4 4 0 0 1-4 4h-4.500L8 20.600V17H7a4 4 0 0 1-4-4V8a4 4 0 0 1 4-4z')
TRAY = B('M3 13.600h4.600l1.600 2.800h5.600l1.600-2.800H21v4.800a2.200 2.200 0 0 1-2.200 2.200H5.200A2.200 2.200 0 0 1 3 18.400z')
CARD = B(R(4.4, 3, 15.2, 18, 3))
RECEIPT = B('M5 3.400h14v17.200l-2.400-1.600-2.300 1.600-2.300-1.600-2.300 1.600-2.300-1.600L5 20.600z')
CLIP = B(R(4.4, 4.4, 15.2, 16.6, 3)) + F(R(8.6, 2.6, 6.8, 3.6, 1.4))
TREE = B('M12 2.600 6.800 9h2.400L5.200 14.400h2.600L4.400 18.600h15.200l-3.400-4.200h2.600L14.800 9h2.400z')
MOUNT = B('M2.600 20.200 9.400 7.400a1.200 1.200 0 0 1 2.100 0l3 5.400 1.500-2.300a1.200 1.200 0 0 1 2 .1l3.900 8a1.100 1.100 0 0 1-1 1.600z')
HELM = B('M4.400 18.800V12a7.600 7.600 0 0 1 15.200 0v6.800h-4.800v-5.200H9.200v5.200z') + L('M12 4.600v5.200')
HAT = F(poly(ngon(4, 1.5, 0, 12, 12)))
SQUARES = [R(3.4, 3.4, 7.4, 7.4, 2.2), R(13.2, 3.4, 7.4, 7.4, 2.2), R(3.4, 13.2, 7.4, 7.4, 2.2), R(13.2, 13.2, 7.4, 7.4, 2.2)]
SACK = B('M9 7.600h6c3 2.400 5.200 5.800 5.200 9a4 4 0 0 1-4 4H7.800a4 4 0 0 1-4-4c0-3.200 2.200-6.600 5.200-9z') + L('M9 7.600 7.400 3.800M15 7.600l1.600-3.800M7.400 3.800c3 1 6.200 1 9.200 0')
PERSON = M['profiles']
GEAR = S(gear()) + L(gear(), 1.8) + L(C(12, 12, 3))
HANDBAG = M['items']
WAND = turn(45, B(R(10.400, 7.600, 3.200, 14, 1.4)) + L('M10.400 11.200h3.200', 1.6))
CROSSARROWS = lambda a, b: c(a, L('M4 8.400h15M15.200 4.400l4 4-4 4', 2.300)) + c(b, L('M20 16.400H5M8.800 12.600l-4 3.800 4 4', 2.300))
UP, DOWN, PLUS = L('M12 9.400V2.800M9 5.600l3-3 3 3', 2.2), L('M12 2.800v7.600M8.800 7.400l3.200 3.200 3.200-3.200', 2.2), L('M12 8.600v6.800M8.600 12h6.800', 2.4)


def two(a, big, b, small, x=11.6, y=11.6, k=.54, r=6.6):
    """A symbol with a small second one at its corner: the big one makes room for it."""
    return ('cut', c(a, big), x + 12 * k, y + 12 * k, r, c(b, at(x, y, k, small)))


FISH = M['fishing']
DIAMOND = M['pack']
NOTE = F(C(12, 12, 9))
CHECK, CROSS = L('M4.600 12.800 9.800 18 19.400 6.800', 3.2), L('M5.800 5.800 18.200 18.200M18.200 5.800 5.800 18.200', 3.2)
ROD = L('M4 20.600C8 12.600 12.600 7 19.600 3.400', 2.300) + L('M19.600 3.400v10.800a2.300 2.300 0 0 1-4.600 0', 1.600)
COOKIE = B('M12.600 3a4 4 0 0 0 4.200 4.600A4 4 0 0 0 21 11.800 9 9 0 1 1 12.600 3z') + F(C(8.8, 9.6, 1.2)) + F(C(8.6, 15, 1.2)) + F(C(13, 12.4, 1.1)) + F(C(14.8, 16.8, 1.2))

P = {
    'close': c(RED, CROSS), 'confirm': c(GREEN, CHECK), 'cancel': c(RED, B(C(12, 12, 9)) + L('M5.800 5.800 18.200 18.200', 2.2)),
    'back': c(STEEL, L('M20 12H4.600M11 5.400 4.400 12l6.600 6.600', 2.7)), 'next': c(BLUE, L('M8.600 4.600 16 12l-7.400 7.400', 3)), 'previous': c(BLUE, L('M15.400 4.600 8 12l7.400 7.400', 3)),
    'search': c(SKY, M['search']), 'sort': c(STEEL, L('M7.400 20V4.400M3.600 8.200l3.800-3.800 3.800 3.800', 2.3)) + c(BLUE, L('M16.600 4v15.600M12.800 15.800l3.800 3.800 3.800-3.800', 2.3)),
    'filter': c(TEAL, B('M3.400 4.200h17.200L14.200 12v7.400l-4.400-2.200V12z')), 'settings': c(STEEL, GEAR), 'info': c(BLUE, M['about']),
    'claim': c(GREEN, TRAY) + c(GREEN, L('M12 3v8.200M8.400 7.800 12 11.400l3.600-3.600', 2.3)),
    'profile': c(VIOLET, PERSON), 'profiles': c(VIOLET, L('M8 3h9.600A3.400 3.400 0 0 1 21 6.400V16') + B(R(3, 6.4, 14.4, 14.6, 3)) + F(C(10.2, 11.4, 2)) + L('M6.800 17.600c.5-1.900 1.800-2.800 3.400-2.800s2.900.9 3.400 2.800', 1.7)),
    'skills': c(GOLD, M['events']), 'collections': c(GOLD, ''.join(B(q) for q in SQUARES[:3])) + c(ORANGE, B(SQUARES[3])),
    'recipes': c(ORANGE, BOOK + L('M6 9.200c1.200-.1 2.200 0 3.200.4M6 13c1.200-.1 2.200 0 3.200.4M18 9.200c-1.200-.1-2.200 0-3.200.4M18 13c-1.200-.1-2.200 0-3.200.4', 1.5)),
    'trades': CROSSARROWS(GREEN, TEAL), 'switch_auction': CROSSARROWS(GOLD, BLUE),
    'quests': c(WOOD, B('M6.600 3.400h11A2.400 2.400 0 0 1 20 5.800V8h-3.600v10.400a2.400 2.400 0 0 1-2.400 2.400H5.600a2.400 2.400 0 0 0 2.400-2.400V5.800A2.400 2.400 0 0 0 5.600 3.400z') + L('M11 8.400h2.400M11 12.200h2.400', 1.8)),
    'calendar': c(RED, B(R(3.4, 5, 17.2, 15.6, 3)) + L('M3.400 10h17.200M8 3v3.600M16 3v3.600')) + c(WHITE, F(C(8, 14.8, 1.2)) + F(C(12, 14.8, 1.2)) + F(C(16, 14.8, 1.2))),
    'storage': c(WOOD, B('M3 10.6A5.600 5.600 0 0 1 8.600 5h6.800A5.600 5.600 0 0 1 21 10.600V17a2.600 2.600 0 0 1-2.600 2.600H5.600A2.600 2.600 0 0 1 3 17z') + L('M3 11.600h6.200M14.800 11.600H21')) + c(GOLD, B(R(9.4, 9.4, 5.2, 5.2, 1.6))),
    'bags': c(PINK, HANDBAG), 'fishing_bag': c(SKY, HANDBAG + at(6.8, 9.4, .44, FISH)), 'accessory_bag': c(VIOLET, HANDBAG) + c(GOLD, F(poly(ngon(4, 2.9, 0, 12, 15.4)))),
    'sacks': c(WOOD, SACK), 'pets': c(PINK, PAW), 'skill_taming': c(ORANGE, PAW),
    'crafting': c(WOOD, B(R(3.4, 3.4, 17.2, 17.2, 3.4)) + L('M9.100 3.800v16.400M14.900 3.800v16.400M3.800 9.100h16.400M3.800 14.900h16.400', 1.6)),
    'wardrobe': c(VIOLET, L('M9.400 6.400A2.600 2.600 0 1 1 12 9v2', 2) + B('M12 11 21 17a1.300 1.300 0 0 1-.7 2.400H3.700A1.300 1.300 0 0 1 3 17z')),
    'bank': c(GOLD, BANK), 'bank_coop': two(GOLD, BANK, TEAL, PEOPLE), 'bank_upgrades': two(GOLD, BANK, GREEN, L('M12 20.500V4.500M5 11.500l7-7 7 7', 4)),
    'museum': c(STEEL, BANK) + c(GOLD, F(C(12, 6.4, .9))),
    'travel': c(BLUE, B(C(12, 12, 9))) + c(WHITE, F('M15.900 8.100 13.600 13.600 8.100 15.900 10.400 10.400z')), 'cookie': c(WOOD, COOKIE),
    'potions': c(PINK, FLASK), 'skill_alchemy': c(PINK, FLASK + F(C(10.4, 16.8, 1.1)) + F(C(13.8, 14.6, .9))),
    'quiver': c(WOOD, B('M7 10h10l-1.200 9.400a1.800 1.800 0 0 1-1.800 1.600h-4a1.800 1.800 0 0 1-1.800-1.600z')) + c(STEEL, L('M9.400 10V3.400M14.600 10V3.400M12 10V5.400M7.600 5l1.800-1.800L11.200 5M12.800 5l1.800-1.800L16.400 5', 1.7)),
    'bestiary': c(RED, BOOK) + c(WHITE, at(14, 8, .3, PAW)) + c(RED, L('M6 9.600c1.200-.1 2.200 0 3.200.4M6 13.400c1.200-.1 2.200 0 3.200.4', 1.5)),
    'leveling': c(GREEN, B(R(3.2, 14.4, 4.4, 6.4, 1.3)) + B(R(9.8, 11.2, 4.4, 9.6, 1.3)) + B(R(16.4, 8, 4.4, 12.800, 1.3))) + c(GOLD, L('M3.600 9.800 10 5l3 2.200 5.600-4.400', 2)),
    'effects': c(VIOLET, S(spark(10, 13, 8.2)) + L(spark(10, 13, 8.2), 1.8)) + c(PINK, F(spark(18.6, 5.4, 3.3))),
    'cat_cosmetics': c(PINK, S(spark(10, 13, 8.2)) + L(spark(10, 13, 8.2), 1.8)) + c(GOLD, F(spark(18.6, 5.4, 3.3))),
    'orders': c(BLUE, CLIP + L('M8.400 11h7.200M8.400 15.400h4.600', 1.9)), 'transactions': c(BLUE, RECEIPT + L('M9 8.400h6M9 12.400h6', 1.9)),
    'auctions': c(GOLD, HAMMER + L('M13.600 21h7.400')), 'bids': two(GOLD, HAMMER, GREEN, COIN), 'create_auction': two(GOLD, HAMMER, GREEN, B(C(12, 12, 9.4)) + L('M12 7.600v8.800M7.600 12h8.800', 3)),
    'auction_house': c(GOLD, B('M4.400 10.400 12 3.800l7.600 6.600v8.400a2.200 2.200 0 0 1-2.200 2.200H6.600a2.200 2.200 0 0 1-2.200-2.200z') + at(6.4, 9, .5, HAMMER)),
    'browse': c(TEAL, ''.join(B(q) for q in SQUARES[:3])) + c(GOLD, B(C(16, 16, 3)) + L('M18.400 18.400l2.800 2.800', 2.2)),
    'sell_now': c(GREEN, at(1.8, 4.4, .82, COIN)) + c(GREEN, L('M19 11V3.400M16 6.200l3-3 3 3', 2.1)), 'buy_now': c(BLUE, CART), 'buy_order': two(BLUE, CART, GOLD, B(C(12, 12, 9.4)) + L('M12 7v5.400l3.600 2.400', 2.8), 12.4, 1, .46, 6),
    'sell_offer': c(ORANGE, TAG), 'price': c(GOLD, TAG) + c(GOLD, L('M10.600 13.400l3.200 3.200', 1.9)), 'sell_item': two(GREEN, TAG, GREEN, L('M12 20.500V4.500M5 11.500l7-7 7 7', 4), 11.8, 11, .52, 6.4),
    'amount': c(STEEL, B(R(2.6, 5.4, 18.8, 13.2, 3.6)) + L('M6.400 10.200 7.800 9.200v5.600M10.600 10a1.500 1.500 0 1 1 2.600 1.200l-2.600 3.600h3M16.200 9.400h2.400l-1.400 2c1 0 1.600.7 1.600 1.600 0 1.300-1.500 2.100-2.800 1.300', 1.4)),
    'bazaar': c(ORANGE, M['shop']), 'shop': c(PINK, M['shop']),
    'history': c(BLUE, L('M4.200 8.600A8.600 8.600 0 1 1 3.400 12M4 3.800v5h5') + S(C(12, 12, 8.4)) + L('M12 7.600V12l3 2')), 'reset': c(RED, L('M19.600 8.400A8.600 8.600 0 1 0 20.600 12M20 3.600v5h-5', 2.4)),
    'duration': c(SKY, B('M6.400 3.200h11.200c0 4.600-1.800 6.600-4.200 8.800 2.400 2.200 4.200 4.200 4.200 8.800H6.400c0-4.600 1.800-6.600 4.200-8.800C8.200 9.800 6.400 7.800 6.400 3.200z') + L('M5 3.200h14M5 20.800h14')),
    'time_pocket': c(GOLD, at(0, .4, 1, CLOCK) + L('M9.600 2.800h4.800M12 2.800v2.400')),
    'select_item': c(BLUE, L('M18.600 8V6.400A2.800 2.800 0 0 0 15.800 3.600H6.400a2.800 2.800 0 0 0-2.800 2.800v9.400a2.800 2.800 0 0 0 2.800 2.800H8') + S(R(3.6, 3.6, 15, 15, 2.8))) + c(WHITE, B('M10.600 10.600 21.400 14.400l-4.800 2.200-2.200 4.800z')),
    'cat_weapons': c(RED, SWORD), 'skill_combat': c(RED, SWORD), 'cat_combat': c(RED, M['fights']),
    'cat_armor': c(SKY, SHIRT), 'equipment': c(SKY, HELM), 'loadouts': c(TEAL, B('M12 3 21 7.800l-9 4.800-9-4.800z') + L('M3 12.200l9 4.800 9-4.800M3 16.400l9 4.800 9-4.800')),
    'cat_accessories': c(GOLD, L(C(12, 15, 6.2), 2.2)) + c(VIOLET, B('M9 3h6l2 2.600-5 4-5-4z')), 'cat_consumables': c(RED, B('M12 7.800c-1.800-1.400-7.800-1.600-7.800 4.800 0 4.400 3 8.600 5.400 8.600 1 0 1.500-.6 2.400-.6s1.400.6 2.400.6c2.400 0 5.400-4.200 5.400-8.600 0-6.400-6-6.200-7.800-4.800z')) + c(GREEN, L('M12 7.600c0-2.400 1.200-4 3.400-4.600', 2.2)),
    'cat_blocks': c(WOOD, CUBE), 'cat_misc': c(STEEL, M['tools']), 'cat_oddities': c(VIOLET, B(C(12, 10.4, 7.4)) + L('M6.400 20.800h11.200M8.800 17.400l-1 3.200M15.200 17.400l1 3.200')) + c(WHITE, F(spark(12, 10.4, 3.4))),
    'cat_farming': c(GOLD, WHEAT), 'skill_farming': c(GOLD, WHEAT), 'cat_mining': c(SKY, PICK), 'skill_mining': c(SKY, turn(45, B('M3 9.6C7.6 3.6 16.4 3.6 21 9.6C16.6 7 7.4 7 3 9.6z'))) + c(WOOD, turn(45, L('M12 7.8V22', 2.5))),
    'cat_woods': c(GREEN, TREE) + c(WOOD, L('M12 18.800v3', 2.4)),
    'skill_foraging': c(WOOD, L('M5 20.600 15 7.600', 2.500)) + c(GREEN, B('M10.600 5.600 15.800 2.800c4 1.600 5.800 5 5.400 9.200L16 11z')),
    'skill_fishing': c(SKY, ROD) + c(ORANGE, B(C(6.6, 16, 1.4))), 'skill_enchanting': c(VIOLET, BOOK) + c(PINK, F(spark(16.6, 11.6, 2.8))) + c(VIOLET, L('M6 9.600c1.200-.1 2.200 0 3.200.4M6 13.400c1.200-.1 2.200 0 3.200.4', 1.5)),
    'skill_carpentry': c(WOOD, turn(45, L('M12 9.400V22', 2.6))) + c(STEEL, turn(45, B(R(5.6, 2.800, 12.8, 6.4, 1.8)))),
    'skill_runecrafting': c(VIOLET, B(poly(ngon(6, 9.6))) + L('M12 7v10M8.200 9.200l7.600 5.600M15.800 9.200l-7.600 5.600', 1.9)), 'skill_social': c(GREEN, PEOPLE),
    'skill_hunting': c(ORANGE, L(C(12, 12, 9)) + B(C(12, 12, 4.4)) + F(C(12, 12, 1))), 'skill_dungeoneering': c('#dfe4ec', M['dungeons']),
    'hotm': ('cut', c(SKY, MOUNT), 18.8, 5.6, 5.2, c(RED, at(13.8, .6, .42, B(HEARTLINE)))), 'hotf': ('cut', c(GREEN, at(-1.6, 1, .96, TREE + L('M12 18.800v3'))), 18, 6.8, 5.4, c(RED, at(13, 1.8, .42, B(HEARTLINE)))),
    'stats': c(BLUE, B(R(3.4, 13, 4.2, 7.6, 1.2)) + B(R(9.9, 3.6, 4.2, 17, 1.2)) + B(R(16.4, 8.4, 4.2, 12.2, 1.2))),
    'tuning': c(STEEL, L('M5.400 3.400v17.200M12 3.400v17.200M18.600 3.400v17.200')) + c(BLUE, F(C(5.4, 14.6, 2.5)) + F(C(12, 8, 2.5)) + F(C(18.6, 12.6, 2.5))),
    'deposit': c(GREEN, TRAY) + c(GOLD, at(6.6, .2, .45, COIN)) + c(GREEN, L('M2.8 10.400V7.600M21.200 10.400V7.600', 1.600)), 'withdraw': c(ORANGE, L('M7.600 9.400H6A3 3 0 0 0 3 12.400v5.200a3 3 0 0 0 3 3h12a3 3 0 0 0 3-3v-5.200a3 3 0 0 0-3-3h-1.600') + S(R(3, 9.4, 18, 11.2, 3)) + L('M12 15.600V3.400M8.200 7l3.800-3.800L15.800 7', 2.3)),
    'set_personal': two(VIOLET, PERSON, STEEL, S(gear()) + L(gear(), 2.6) + L(C(12, 12, 2.6), 2.6), 11.4, 10.8, .54), 'set_comms': c(BLUE, BUBBLE + L('M7.600 8.800h8.800M7.600 12.400h5.400', 1.9)), 'set_chat': c(TEAL, M['chat']),
    'set_ui': c(BLUE, B(R(3, 4, 18, 16, 3.4)) + L('M3.400 9.200h17.200M9.600 9.400v10.400', 1.9)), 'set_api': c(TEAL, L('M7.400 6.400 2.800 12l4.600 5.600M16.600 6.400 21.200 12l-4.600 5.600', 2.400)) + c(WHITE, L('M13.800 4.400 10.200 19.600', 2.1)),
    'set_island': c(GREEN, M['islands']), 'set_garden': c(LIME, SPROUT), 'set_sounds': c(BLUE, B('M3.400 9.400h3.800L12.200 5v14l-5-4.400H3.400z') + L('M15.800 9a4.400 4.400 0 0 1 0 6M18.600 6.200a8.200 8.200 0 0 1 0 11.600')),
    'widgets': c(TEAL, B(SQUARES[0]) + B(SQUARES[3])) + c(BLUE, B(SQUARES[2]) + B(C(16.9, 7.1, 3.7))),
    'gift': c(RED, B(R(4.4, 11, 15.2, 9.8, 2)) + B(R(3, 7, 18, 4.2, 1.4))) + c(GOLD, L('M12 7v13.600M12 7C8.400 7 7 5.600 7.400 4.200S10.800 2.800 12 7zM12 7c3.600 0 5-1.400 4.600-2.800S13.200 2.800 12 7z', 1.9)),
    'emblem': c(GOLD, B(star(12, 12, 10, 8, 9)) + F(star(12, 12.2, 4.4, 1.9))), 'special': c(VIOLET, B(star(10.6, 13.4, 8.8, 4))) + c(GOLD, F(spark(19.2, 4.8, 3))),
    'wisdom': c(GOLD, B('M12 2.800a6.800 6.800 0 0 0-3.800 12.400c.6.500 1 1.200 1 2h5.600c0-.8.4-1.500 1-2A6.800 6.800 0 0 0 12 2.800z') + L('M9.800 20.800h4.400')),
    'anvil': c(STEEL, M['skyforge']), 'enchant': c(VIOLET, turn(-90, WAND)) + c(PINK, F(spark(6.6, 6.4, 3)) + F(spark(19.8, 15.8, 2.2))), 'xp': c(LIME, FLASK) + c(LIME, F(spark(12, 15.8, 2.8))),
    'eye': c(TEAL, M['end']), 'hex': c(VIOLET, B(poly(ngon(6, 9.8)))) + c(PINK, S(poly(ngon(6, 5))) + L(poly(ngon(6, 5)), 1.7)), 'fame': c(GOLD, TROPHY),
    'bits': c(SKY, S('M12 2.600 18.400 12 12 21.400 5.600 12z') + L('M12 2.600 18.400 12 12 21.400 5.600 12zM5.600 12h12.800M12 2.600 9.400 12 12 21.400l2.600-9.400z', 1.7)), 'gems': c(PINK, DIAMOND), 'skyblock_menu': c(TEAL, DIAMOND),
    'graph': c(GREEN, M['money']), 'ignore': c(RED, HANDBAG + L('M3.400 3.400 20.600 20.600', 2.6)), 'advanced': c(STEEL, at(0, 0, .68, GEAR)) + c(BLUE, at(12, 12, .5, S(gear()) + L(gear(), 2.4) + L(C(12, 12, 2.6), 2.4))),
    'room': c(GREEN, L('M3.400 8.400V6A2.600 2.600 0 0 1 6 3.400h2.400M15.600 3.400H18A2.600 2.600 0 0 1 20.600 6v2.400M20.600 15.600V18a2.600 2.600 0 0 1-2.600 2.600h-2.400M8.400 20.600H6A2.600 2.600 0 0 1 3.400 18v-2.400', 2.3) + B(R(8.2, 8.2, 7.6, 7.6, 1.8))),
    'toggle_effects': c(GREEN, B(R(2.4, 6, 19.2, 12, 6))) + c(WHITE, F(C(15.6, 12, 3.6))),
}


def light(im):
    """A soft light from above: the same colour, a little brighter at the top."""
    n = im.height; g = Image.linear_gradient('L').resize(im.size)
    a = im.getchannel('A'); rgb = im.convert('RGB')
    up = Image.blend(rgb, Image.new('RGB', im.size, 'white'), .20); low = Image.blend(rgb, Image.new('RGB', im.size, 'black'), .08)
    out = Image.composite(low, up, g).convert('RGBA'); out.putalpha(a); return out


def icon(name, size=512):
    if name == 'filler': return draw('<circle cx="12" cy="12" r="1.3" fill="#fff" fill-opacity=".10"/>', size)
    b = P[name]; fit = lambda s: f'<g transform="translate(12 12) scale(.9) translate(-12 -12)">{s}</g>'
    if isinstance(b, tuple):
        _, big, x, y, r, small = b; im = draw(fit(big), size); hole = draw(fit(f'<circle cx="{x}" cy="{y}" r="{r}" fill="#fff"/>'), size).getchannel('A')
        im.putalpha(ImageChops.subtract(im.getchannel('A'), hole)); im.alpha_composite(draw(fit(small), size))
    else: im = draw(fit(b), size)
    im = light(im); a = im.getchannel('A')
    small = a.resize((size // 4,) * 2, Image.LANCZOS)  # the edge: found on a quarter of the size, it is soft anyway
    edge = small.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(size / 230)).resize(im.size, Image.BICUBIC).point(lambda v: int(v * .88))
    out = Image.new('RGBA', im.size, (10, 14, 22, 0)); out.putalpha(edge); out.alpha_composite(im); return out


if __name__ == '__main__':
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else OUT
    rows = [l.split('\t')[0].strip() for l in (ROOT / 'src/main/resources/assets/skyglass/data/menu_skins.tsv').read_text().splitlines() if l.strip() and not l.startswith('#')]
    names = list(dict.fromkeys(rows)) + ['skyblock_menu', 'filler']
    assert set(names) == set(P) | {'filler'}, set(names) ^ (set(P) | {'filler'})
    with ThreadPoolExecutor(6) as pool: got = dict(zip(names, pool.map(icon, names)))
    for n, im in got.items(): im.save(out / f'{n}.png')
    if len(sys.argv) > 1:
        from PIL import ImageDraw
        s, k = 84, 16; h = (len(names) + k - 1) // k; p = Image.new('RGB', (k * s, h * 96 + 4 * 46), (20, 22, 28)); d = ImageDraw.Draw(p)
        for i, n in enumerate(sorted(names)):
            q = got[n].resize((64, 64), Image.LANCZOS); x, y = i % k * s, i // k * 96; p.paste(q, (x + 10, y + 4), q); d.text((x + 3, y + 72), n[:13], fill=(170, 175, 185))
        d.rectangle((0, h * 96 + 92, k * s, p.height), fill=(198, 198, 198))
        for i, n in enumerate(sorted(names)):
            q = got[n].resize((32, 32), Image.LANCZOS)
            for o in (0, 92): p.paste(q, (4 + i % 33 * 40, h * 96 + 2 + o + i // 33 * 44 % 88), q) if i < 66 else None
        p.save(sys.argv[1])
    print(len(names), 'icons')
