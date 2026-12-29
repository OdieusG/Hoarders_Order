"""
Starts one test server through Gradle, runs the server-side checks over RCON, then (with BOTVER set to a
Minecraft version that mineflayer supports) the player checks in bot.js, and stops the server.

    python3 testing/servertest.py :1.21.1-fabric:runServer run/fabric/1.21.1 build/test-fabric-1.21.1.log

Running a test server accepts the Minecraft EULA for that run folder (eula.txt). Needs Java 21 and 25,
Python 3, and Node with mineflayer (npm install mineflayer in testing/) for the player checks.
"""
import os, re, subprocess, sys, time
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)
sys.path.insert(0, HERE)
REPO = '/tmp/ho'
from rcon import Rcon
task, rundir, log = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(rundir, exist_ok=True)
for f in ['world', 'config/hoardersorder.toml', 'plugins/HoardersOrder/config.toml']:
    subprocess.run(['rm', '-rf', os.path.join(rundir, f)])
open(os.path.join(rundir, 'eula.txt'), 'w').write('eula=true\n')
GAME_PORT = int(os.environ.get('GAMEPORT', '25565'))
RCON_PORT = int(os.environ.get('RCONPORT', '25575'))
open(os.path.join(rundir, 'server.properties'), 'w').write(f'''server-port={GAME_PORT}
enable-rcon=true
rcon.port={RCON_PORT}
rcon.password=localtestonly
online-mode=false
level-type=minecraft\\:flat
spawn-protection=0
max-tick-time=-1
view-distance=4
simulation-distance=4
generate-structures=false
spawn-monsters=false
''')
env = dict(os.environ)
env['JAVA_TOOL_OPTIONS'] = env.get('JAVA_TOOL_OPTIONS', '').replace('-XX:-UseBASE64Intrinsics', '')
out = open(log, 'w')
if task.startswith('cmd:'):
    # A real server (installed loader plus the release jar) started by a shell command in the run folder.
    p = subprocess.Popen(['bash', '-c', task[4:]], cwd=rundir, env=env, stdout=out, stderr=subprocess.STDOUT,
                         stdin=subprocess.PIPE)
else:
  p = subprocess.Popen([os.path.join(REPO, 'gradlew'), task, '--max-workers=2'], cwd=REPO, env=env, stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.PIPE)
start = time.time(); ok = False
while time.time() - start < 900:
    time.sleep(3)
    text = open(log, errors='replace').read()
    if re.search(r'Done \(\d', text): ok = True; break
    if p.poll() is not None: break
if not ok:
    print('SERVER DID NOT START'); p.kill(); print(open(log, errors='replace').read()[-3000:]); sys.exit(1)
time.sleep(3)
r = Rcon('127.0.0.1', RCON_PORT, 'localtestonly')
results = []
def check(name, cond, detail=''):
    results.append((name, cond)); print(('PASS ' if cond else 'FAIL ') + name + ('' if cond else '  -> ' + detail))
def c(x):
    return r.cmd(x)
GEAR = '{"minecraft:max_stack_size":16,"!minecraft:max_damage":{}}'
c('forceload add -16 -16 16 16'); c('gamerule doTileDrops true'); c('kill @e[type=!player]')
if not os.environ.get('BOTONLY'):
    check('reload command', 'Reloaded' in c('hoardersorder reload'))
    def item_at(x, y, z, nbt):
        c('kill @e[type=item]')
        c(f'summon item {x} {y} {z} {{NoGravity:1b,Item:{nbt}}}')
        time.sleep(0.3)
        return c(f'data get entity @e[type=item,limit=1,sort=nearest,x={x},y={y},z={z}] Item')
    o = item_at(0, -50, 0, '{id:"minecraft:elytra",count:1}')
    check('dropped pristine elytra becomes stackable (16)', re.search(r'max_stack_size"?: ?16', o) and '!minecraft:max_damage' in o, o)
    o = item_at(0, -50, 0, '{id:"minecraft:elytra",count:1,components:{"minecraft:damage":5}}')
    check('dropped damaged elytra stays single', 'max_stack_size' not in o and 'damage' in o, o)
    o = item_at(0, -50, 0, '{id:"minecraft:diamond_sword",count:1,components:{"minecraft:custom_name":"\\"Bob\\""}}')
    check('dropped renamed sword stays single', 'max_stack_size' not in o, o)
    old_ench = re.match(r'^1\.21\.[1-4]$', os.path.basename(os.path.normpath(rundir))) is not None
    ENCH = '{levels:{"minecraft:sharpness":2}}' if old_ench else '{"minecraft:sharpness":2}'
    o = item_at(0, -50, 0, '{id:"minecraft:diamond_sword",count:1,components:{"minecraft:enchantments":' + ENCH + '}}')
    o2 = c('data get entity @e[type=item,limit=1,sort=nearest,x=0,y=-50,z=0] Item.components."minecraft:max_stack_size"')
    o3 = c('data get entity @e[type=item,limit=1,sort=nearest,x=0,y=-50,z=0] Item.components."minecraft:enchantments"')
    check('dropped Sharpness sword becomes stackable (16) and keeps Sharpness', 'sharpness' in o3 and (re.search(r'max_stack_size"?: ?16', o) is not None or re.search(r'data: ?16\b', o2) is not None), o + ' | ' + o2 + ' | ' + o3)
    o = item_at(0, -50, 0, '{id:"minecraft:diamond_sword",count:1,components:{"minecraft:enchantments":' + ENCH + ',"minecraft:repair_cost":1}}')
    check('dropped anvil-made Sharpness sword stays single', 'max_stack_size' not in o, o)
    o = item_at(0, -50, 0, '{id:"minecraft:minecart",count:1}')
    check('dropped minecart becomes stackable (16)', re.search(r'max_stack_size"?: ?16', o) is not None, o)
    o = item_at(0, -50, 0, '{id:"minecraft:chest_minecart",count:1}')
    check('dropped chest minecart becomes stackable (16)', re.search(r'max_stack_size"?: ?16', o) is not None, o)
    # shulker boxes: place then break
    c('kill @e[type=item]'); c('setblock 2 -60 0 minecraft:red_shulker_box'); c('setblock 2 -60 0 minecraft:air destroy'); time.sleep(0.5)
    o = c('data get entity @e[type=item,limit=1,sort=nearest,x=2,y=-60,z=0] Item')
    check('mined empty shulker drops stackable (64)', 'red_shulker_box' in o and re.search(r'max_stack_size"?: ?64', o) is not None, o)
    c('kill @e[type=item]'); c('setblock 2 -60 0 minecraft:red_shulker_box{Items:[{Slot:0b,id:"minecraft:dirt",count:1}]}'); c('setblock 2 -60 0 minecraft:air destroy'); time.sleep(0.5)
    o = c('data get entity @e[type=item,limit=1,sort=nearest,x=2,y=-60,z=0] Item.components')
    o2 = c('data get entity @e[type=item,limit=1,sort=nearest,x=2,y=-60,z=0] Item.components."minecraft:container"[0].item.id')
    check('mined filled shulker drops single with dirt inside', 'dirt' in o2 and 'max_stack_size' not in o, o + ' | ' + o2)
    # dispenser places one minecart from a stack
    c('kill @e[type=item]'); c('kill @e[type=minecart]')
    c('setblock 4 -60 0 minecraft:rail')
    c('setblock 4 -59 0 minecraft:dispenser[facing=down]{Items:[{Slot:0b,id:"minecraft:minecart",count:5,components:{"minecraft:max_stack_size":16}}]}')
    c('setblock 4 -58 0 minecraft:redstone_block'); time.sleep(1.5)
    o1 = c('execute if entity @e[type=minecart]'); o2 = c('data get block 4 -59 0 Items[0].count')
    check('dispenser places exactly 1 minecart from a stack of 5', re.search(r'(?i)count: ?1\b', o1) is not None and re.search(r'\b4\b', o2) is not None, o1 + ' | ' + o2)
    # dispenser splits stacked shears before firing
    ENCH_UNB = '{levels:{"minecraft:unbreaking":1}}' if re.match(r'^1\.21\.[1-4]$', os.path.basename(os.path.normpath(rundir))) else '{"minecraft:unbreaking":1}'
    c('setblock 6 -59 0 minecraft:dispenser[facing=up]{Items:[{Slot:0b,id:"minecraft:shears",count:3,components:' + GEAR + '}]}')
    c('setblock 6 -58 0 minecraft:redstone_block'); time.sleep(1.5)
    o = ' | '.join(c(f'data get block 6 -59 0 Items[{i}]') for i in range(3))
    check('dispenser turns stacked shears into normal singles', o.count('minecraft:shears') == 3 and 'max_stack_size' not in o and o.count('count: 1') == 3, o)
    c('setblock 16 -59 0 minecraft:dispenser[facing=up]{Items:[{Slot:0b,id:"minecraft:shears",count:3,components:{"minecraft:max_stack_size":16,"!minecraft:max_damage":{},"minecraft:enchantments":' + ENCH_UNB + '}}]}')
    c('setblock 16 -58 0 minecraft:redstone_block'); time.sleep(1.5)
    o = c('execute if items block 16 -59 0 container.* minecraft:shears[minecraft:enchantments=' + ENCH_UNB + ',minecraft:max_stack_size=1]')
    o2 = c('data get block 16 -59 0 Items[2].count')
    check('dispenser turns stacked Unbreaking shears into 3 normal singles that all keep Unbreaking', re.search(r'(?i)count: ?3\b', o) is not None and re.search(r'\b1\b', o2) is not None, o + ' | ' + o2)
    ver = os.path.basename(os.path.normpath(rundir))
    old_books = re.match(r'^1\.21\.[1-4]$', ver) is not None
    BOOK = '{"minecraft:stored_enchantments":{levels:{"minecraft:mending":1}}}' if old_books else '{"minecraft:stored_enchantments":{"minecraft:mending":1}}'
    o = item_at(0, -50, 0, '{id:"minecraft:enchanted_book",count:1,components:' + BOOK + '}')
    o2 = c('data get entity @e[type=item,limit=1,sort=nearest,x=0,y=-50,z=0] Item.components."minecraft:max_stack_size"')
    check('dropped Mending book becomes stackable (16)', re.search(r'max_stack_size"?: ?16', o) is not None or re.search(r'data: ?16\b', o2) is not None, o + ' | ' + o2)
    o = item_at(0, -50, 0, '{id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:regeneration"}}}')
    check('dropped potion becomes stackable (16)', re.search(r'max_stack_size"?: ?16', o) is not None, o)
    o = item_at(0, -50, 0, '{id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:regeneration"},"minecraft:custom_name":"\\"Bob\\""}}')
    check('dropped named potion stays single', 'max_stack_size' not in o, o)
    for item in ['lava_bucket', 'oak_boat', 'chest_minecart', 'red_bed', 'totem_of_undying', 'music_disc_cat', 'saddle', 'spyglass', 'cake', 'mushroom_stew', 'writable_book']:
        o = item_at(0, -50, 0, '{id:"minecraft:' + item + '",count:1}')
        check(f'dropped {item} becomes stackable (16)', re.search(r'max_stack_size"?: ?16', o) is not None, o)
    o = item_at(0, -50, 0, '{id:"minecraft:bundle",count:1}')
    check('dropped bundle left alone', 'max_stack_size' not in o, o)
    # dispenser empties one water bucket from a stack and keeps the empty bucket
    c('setblock 8 -59 0 minecraft:dispenser[facing=down]{Items:[{Slot:0b,id:"minecraft:water_bucket",count:3,components:{"minecraft:max_stack_size":16}}]}')
    c('setblock 8 -58 0 minecraft:redstone_block'); time.sleep(1.5)
    o1 = c('execute if items block 8 -59 0 container.* minecraft:water_bucket'); o2 = c('execute if items block 8 -59 0 container.* minecraft:bucket')
    check('dispenser empties 1 water bucket from 3 and keeps the empty bucket', re.search(r'(?i)count: ?2\b', o1) is not None and re.search(r'(?i)count: ?1\b', o2) is not None, o1 + ' | ' + o2)
    c('fill 7 -60 -1 9 -60 1 minecraft:air')
    # hoppers feed a furnace one lava bucket at a time
    c('setblock 12 -60 0 minecraft:furnace')
    c('setblock 13 -60 0 minecraft:hopper[facing=west]{Items:[{Slot:0b,id:"minecraft:lava_bucket",count:3,components:{"minecraft:max_stack_size":16}}]}')
    time.sleep(2.5)
    o1 = c('execute if items block 12 -60 0 container.1 minecraft:lava_bucket'); o2 = c('execute if items block 13 -60 0 container.* minecraft:lava_bucket')
    check('hopper puts only 1 lava bucket into a furnace fuel slot', re.search(r'(?i)count: ?1\b', o1) is not None and re.search(r'(?i)count: ?2\b', o2) is not None, o1 + ' | ' + o2)
    # config set changes the stack size live
    check('set command', 'pristine_gear_max_stack = 8' in c('hoardersorder set stacking.pristine_gear_max_stack 8'))
    o = item_at(0, -50, 0, '{id:"minecraft:elytra",count:1}')
    check('new stack size applies (8)', re.search(r'max_stack_size"?: ?8', o) is not None, o)
    c('hoardersorder set stacking.enable_pristine_gear_stacking false')
    o = item_at(0, -50, 0, '{id:"minecraft:elytra",count:1,components:' + GEAR + '}')
    check('turning gear off makes a dropped stackable elytra normal again', 'max_stack_size' not in o and 'max_damage' not in o, o)
    c('hoardersorder set stacking.enable_pristine_gear_stacking true'); c('hoardersorder set stacking.pristine_gear_max_stack 16')
if not os.environ.get('BOTONLY'):
  cfg = [f for f in ['config/hoardersorder.toml', 'plugins/HoardersOrder/config.toml'] if os.path.exists(os.path.join(rundir, f))]
  check('config file saved', bool(cfg) and 'pristine_gear_max_stack = 16' in open(os.path.join(rundir, cfg[0])).read(), str(cfg))
text = open(log, errors='replace').read()
check('no errors from the mod in the log', not re.search(r'(?i)(hoardersorder|Hoarder).*(exception|error)|Mixin apply.*failed', text), '')
botver = os.environ.get('BOTVER')
# mineflayer joins Forge servers but stalls there, so Forge gets the server checks only.
if '-forge:' in task:
    botver = None
if botver:
    c('op Tester')
    try:
        b = subprocess.run(['node', '/tmp/bot/bot.js', botver], capture_output=True, text=True, timeout=300)
    except subprocess.TimeoutExpired as e:
        b = subprocess.CompletedProcess(e.cmd, 1, (e.stdout or b'').decode() if isinstance(e.stdout, bytes) else (e.stdout or ''), '')
        results.append(('bot: finished in time', False))
    print(b.stdout.strip()[-4000:]); print(b.stderr.strip()[-1500:])
    for line in b.stdout.splitlines():
        if line.startswith('PASS ') or line.startswith('FAIL '):
            results.append(('bot: ' + line[5:], line.startswith('PASS')))
    text = open(log, errors='replace').read()
    check('no errors from the mod in the log after the player checks', not re.search(r'(?i)(hoardersorder|Hoarder).*(exception|error)|Mixin apply.*failed', text), '')
try:
    Rcon('127.0.0.1', RCON_PORT, 'localtestonly').cmd('stop')
except Exception:
    pass
try:
    p.wait(timeout=120)
except Exception:
    p.kill()
failed = [n for n, ok in results if not ok]
for n in failed:
    print('FAIL ' + n)
print(f'RESULT {len(results) - len(failed)}/{len(results)} passed')
sys.exit(1 if failed else 0)
