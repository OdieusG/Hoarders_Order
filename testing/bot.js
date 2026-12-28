// Player-side checks for Hoarder's Order, run by servertest.py. Usage: node bot.js <minecraft version>
const mineflayer = require('mineflayer')
const { Vec3 } = require('vec3')
const version = process.argv[2]
const bot = mineflayer.createBot({ host: '127.0.0.1', port: 25565, username: 'Tester', version, auth: 'offline' })
const sleep = ms => new Promise(r => setTimeout(r, ms))
const net = require('net')
// Commands and checks go through RCON (as the server), so they don't depend on chat.
function rcon(command) {
  return new Promise((resolve, reject) => {
    const s = net.connect(25575, '127.0.0.1')
    let buf = Buffer.alloc(0), authed = false
    const send = (id, type, body) => {
      const b = Buffer.from(body, 'utf8'); const p = Buffer.alloc(14 + b.length)
      p.writeInt32LE(10 + b.length, 0); p.writeInt32LE(id, 4); p.writeInt32LE(type, 8); b.copy(p, 12)
      s.write(p)
    }
    s.on('connect', () => send(1, 3, 'localtestonly'))
    s.on('data', d => {
      buf = Buffer.concat([buf, d])
      while (buf.length >= 4) {
        const n = buf.readInt32LE(0); if (buf.length < n + 4) return
        const body = buf.slice(12, 4 + n - 2).toString('utf8'); buf = buf.slice(4 + n)
        if (!authed) { authed = true; send(2, 2, command) } else { s.end(); resolve(body) }
      }
    })
    s.on('error', reject)
  })
}
let fails = 0, passes = 0
function check(name, ok, detail) {
  if (ok) passes++; else fails++
  console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail))
}
async function cmd(c, wait = 400) { const out = await rcon(c); await sleep(wait); return out }
async function count(where, pred) {
  const out = await cmd(`execute if items ${where} ${pred}`)
  const m = out.match(/count: ?(\d+)/i)
  return m ? parseInt(m[1]) : (/failed/i.test(out) ? 0 : -1)
}
async function expectCount(name, where, pred, n) {
  const got = await count(where, pred)
  check(name, got === n, `${where} ${pred}: expected ${n}, got ${got}`)
}
bot.once('spawn', async () => {
  try {
    await sleep(1500)
    await cmd('gamemode survival Tester'); await cmd('effect give Tester minecraft:resistance infinite 255 true')
    await cmd('tp Tester 0 -60 0 0 0')
    await sleep(800)
    bot.setQuickBarSlot(8)
    await cmd('clear Tester')
    // 1. two pristine elytra merge into one stack; a damaged one stays apart
    await cmd('give Tester minecraft:elytra 2', 800)
    await expectCount('two pristine elytra merge into one stack', 'entity Tester container.0', 'minecraft:elytra[minecraft:max_stack_size=16]', 2)
    await cmd('give Tester minecraft:elytra[minecraft:damage=5]', 800)
    await expectCount('a damaged elytra stays single', 'entity Tester container.*', 'minecraft:elytra[minecraft:damage=5,minecraft:max_stack_size=1]', 1)
    // 2. renaming a whole stack: one keeps the name, the rest stay stacked and untouched
    await cmd('clear Tester'); await cmd('give Tester minecraft:elytra 3', 800)
    await cmd('item modify entity Tester container.0 {function:"minecraft:set_name",name:"Wings"}', 800)
    await expectCount('renamed stack: one named elytra comes out single', 'entity Tester container.*', 'minecraft:elytra[minecraft:custom_name,minecraft:max_stack_size=1]', 1)
    await expectCount('renamed stack: the other two stay stacked', 'entity Tester container.*', 'minecraft:elytra[minecraft:max_stack_size=16]', 2)
    // 3. right-click equip from a stack of 3 puts 1 on and leaves 2 in the hand
    await cmd('clear Tester'); await cmd('give Tester minecraft:elytra 3', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    bot.activateItem(); await sleep(300); bot.deactivateItem(); await sleep(900)
    await expectCount('equip: one normal elytra on the chest', 'entity Tester armor.chest', 'minecraft:elytra[minecraft:max_stack_size=1]', 1)
    await expectCount('equip: two left stacked in the hand', 'entity Tester weapon.mainhand', 'minecraft:elytra[minecraft:max_stack_size=16]', 2)
    // 4. mining with a stacked pickaxe: the used one takes wear, the rest stay pristine
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:iron_pickaxe 3', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    await cmd('setblock 0 -60 2 minecraft:stone'); await sleep(400)
    const block = bot.blockAt(new Vec3(0, -60, 2))
    await bot.lookAt(block.position.offset(0.5, 0.5, 0.5), true)
    await bot.dig(block, true); await sleep(900)
    await expectCount('mining: the pickaxe in hand took 1 wear', 'entity Tester weapon.mainhand', 'minecraft:iron_pickaxe[minecraft:damage=1]', 1)
    await expectCount('mining: the other two stay stacked and pristine', 'entity Tester container.*', 'minecraft:iron_pickaxe[minecraft:max_stack_size=16]', 2)
    // 5. attacking with a stacked sword
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:diamond_sword 2', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    await cmd('summon minecraft:pig 0 -60 1.5 {NoAI:1b}', 800)
    await sleep(1000)
    const pig = bot.nearestEntity(e => e.name === 'pig')
    if (pig) { await bot.lookAt(pig.position.offset(0, 0.5, 0), true); await sleep(200); bot.attack(pig); await sleep(900) }
    await expectCount('attack: the sword in hand took wear', 'entity Tester weapon.mainhand', 'minecraft:diamond_sword[minecraft:max_stack_size=1]', 1)
    await expectCount('attack: the other sword stays stacked', 'entity Tester container.*', 'minecraft:diamond_sword[minecraft:max_stack_size=16]', 1)
    await cmd('kill @e[type=minecraft:pig]')
    // 5b. matching enchanted gear stacks; mining with one wears only that one and every pickaxe keeps its enchantment
    const ench = (e) => /^1\.21\.[1-4]$/.test(version) ? `{levels:{"minecraft:${e}":2}}` : `{"minecraft:${e}":2}`
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd(`give Tester minecraft:diamond_sword[minecraft:enchantments=${ench('sharpness')}] 3`, 800)
    await cmd(`give Tester minecraft:diamond_sword[minecraft:enchantments=${ench('sharpness')},minecraft:repair_cost=1]`, 800)
    await expectCount('enchanted: 3 matching Sharpness swords stack', 'entity Tester container.*', `minecraft:diamond_sword[minecraft:enchantments=${ench('sharpness')},minecraft:max_stack_size=16]`, 3)
    await expectCount('enchanted: an anvil-made Sharpness sword stays single', 'entity Tester container.*', 'minecraft:diamond_sword[minecraft:repair_cost=1,minecraft:max_stack_size=1]', 1)
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd(`give Tester minecraft:iron_pickaxe[minecraft:enchantments=${ench('efficiency')}] 3`, 800)
    bot.setQuickBarSlot(0); await sleep(400)
    await cmd('setblock 0 -60 2 minecraft:stone'); await sleep(400)
    const eblock = bot.blockAt(new Vec3(0, -60, 2))
    // mineflayer can't work out dig time for enchanted tools ("enchantments is not iterable"), so dig with raw packets.
    if (eblock) {
      await bot.lookAt(eblock.position.offset(0.5, 0.5, 0.5), true)
      const loc = { x: 0, y: -60, z: 2 }
      bot._client.write('block_dig', { status: 0, location: loc, face: 1, sequence: 1 }); await sleep(1500)
      bot._client.write('block_dig', { status: 2, location: loc, face: 1, sequence: 2 }); await sleep(900)
    }
    await expectCount('enchanted: the pickaxe in hand took 1 wear and kept Efficiency', 'entity Tester weapon.mainhand', `minecraft:iron_pickaxe[minecraft:enchantments=${ench('efficiency')},minecraft:damage=1]`, 1)
    await expectCount('enchanted: the other 2 stay stacked with Efficiency', 'entity Tester container.*', `minecraft:iron_pickaxe[minecraft:enchantments=${ench('efficiency')},minecraft:max_stack_size=16]`, 2)
    // 6. opening a chest merges old empty shulkers (migration); a filled one stays apart
    await cmd('setblock 3 -60 0 minecraft:chest{Items:[{Slot:0b,id:"minecraft:red_shulker_box",count:1},{Slot:1b,id:"minecraft:red_shulker_box",count:1},{Slot:2b,id:"minecraft:red_shulker_box",count:1,components:{"minecraft:container":[{slot:0,item:{id:"minecraft:dirt",count:1}}]}}]}')
    await sleep(500)
    const chest = await bot.openContainer(bot.blockAt(new Vec3(3, -60, 0)))
    await sleep(1000); chest.close(); await sleep(400)
    await expectCount('chest: two old empty shulkers merged into one stack', 'block 3 -60 0 container.0', 'minecraft:red_shulker_box[minecraft:max_stack_size=64]', 2)
    await expectCount('chest: the shulker holding dirt stays single', 'block 3 -60 0 container.*', 'minecraft:red_shulker_box[minecraft:container,minecraft:max_stack_size=1]', 1)
    // 7. placing a stacked empty shulker uses 1; mining it gives the stackable kind back
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:blue_shulker_box 3', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    await cmd('setblock 0 -60 3 minecraft:air'); await cmd('setblock 0 -61 3 minecraft:stone'); await sleep(300)
    const floor = bot.blockAt(new Vec3(0, -61, 3))
    await bot.lookAt(floor.position.offset(0.5, 1, 0.5), true)
    await bot.placeBlock(floor, new Vec3(0, 1, 0)).catch(() => {}); await sleep(900)
    await expectCount('placing a shulker from a stack of 3 leaves 2', 'entity Tester weapon.mainhand', 'minecraft:blue_shulker_box[minecraft:max_stack_size=64]', 2)
    await cmd('setblock 0 -60 3 minecraft:air destroy', 800)
    await cmd('tp @e[type=item] Tester', 1500)
    await expectCount('mined empty shulker merges back into the stack', 'entity Tester container.*', 'minecraft:blue_shulker_box[minecraft:max_stack_size=64]', 3)
    // 8. enchanted books and potions: only identical ones stack
    const oldBooks = /^1\.21\.[1-4]$/.test(version)
    const book = e => oldBooks ? `minecraft:enchanted_book[minecraft:stored_enchantments={levels:{"minecraft:${e}":1}}]`
      : `minecraft:enchanted_book[minecraft:stored_enchantments={"minecraft:${e}":1}]`
    const potion = p => `minecraft:potion[minecraft:potion_contents={potion:"minecraft:${p}"}]`
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd(`give Tester ${book('mending')} 2`, 800); await cmd(`give Tester ${book('unbreaking')} 1`, 800)
    await expectCount('two Mending books merge into one stack', 'entity Tester container.0', 'minecraft:enchanted_book[minecraft:max_stack_size=16]', 2)
    await expectCount('the Unbreaking book stays apart', 'entity Tester container.1', 'minecraft:enchanted_book[minecraft:max_stack_size=16]', 1)
    await cmd('clear Tester')
    await cmd(`give Tester ${potion('regeneration')} 2`, 800); await cmd(`give Tester ${potion('invisibility')} 1`, 800)
    await expectCount('two regeneration potions merge into one stack', 'entity Tester container.0', 'minecraft:potion[minecraft:max_stack_size=16]', 2)
    await expectCount('the invisibility potion stays apart', 'entity Tester container.1', 'minecraft:potion[minecraft:max_stack_size=16]', 1)
    // 9. drinking one potion from a stack of 3 leaves 2 potions and 1 glass bottle
    await cmd('clear Tester'); await cmd(`give Tester ${potion('regeneration')} 3`, 800)
    bot.setQuickBarSlot(0); await sleep(400)
    // mineflayer can't read potion items on some versions and then won't send the use, so send it directly.
    bot._client.write('use_item', { hand: 0, sequence: bot._nextSequence ? bot._nextSequence() : 0,
      rotation: { x: 0, y: 0 } })
    await sleep(2500); bot.deactivateItem(); await sleep(800)
    await expectCount('drinking: 2 potions left', 'entity Tester container.*', 'minecraft:potion', 2)
    await expectCount('drinking: 1 glass bottle back', 'entity Tester container.*', 'minecraft:glass_bottle', 1)
    // 10. emptying one water bucket from a stack of 3
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:water_bucket 3', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    await bot.lookAt(new Vec3(0.5, -61, 2.5), true); await sleep(300)
    bot.activateItem(); await sleep(300); bot.deactivateItem(); await sleep(800)
    await expectCount('water bucket: 2 still full', 'entity Tester container.*', 'minecraft:water_bucket', 2)
    await expectCount('water bucket: 1 empty bucket back', 'entity Tester container.*', 'minecraft:bucket', 1)
    await cmd('fill -3 -60 -3 3 -59 5 minecraft:air', 500)
    // 11. powder snow (vanilla swaps the whole hand for one bucket): split first
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:powder_snow_bucket 3', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    const ground = bot.blockAt(new Vec3(0, -61, 2))
    await bot.lookAt(ground.position.offset(0.5, 1, 0.5), true)
    await bot.activateBlock(ground, new Vec3(0, 1, 0)).catch(() => {}); await sleep(900)
    await expectCount('powder snow: 2 still full', 'entity Tester container.*', 'minecraft:powder_snow_bucket', 2)
    await expectCount('powder snow: 1 empty bucket back', 'entity Tester container.*', 'minecraft:bucket', 1)
    await cmd('fill -3 -60 -3 3 -59 5 minecraft:air', 500)
    // 12. eating one stew from a stack of 2
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:mushroom_stew 2', 800)
    await cmd('effect give Tester minecraft:hunger 3 255', 3500)
    bot.setQuickBarSlot(0); await sleep(400)
    bot.activateItem(); await sleep(2500); bot.deactivateItem(); await sleep(800)
    await expectCount('stew: 1 left', 'entity Tester container.*', 'minecraft:mushroom_stew', 1)
    await expectCount('stew: 1 bowl back', 'entity Tester container.*', 'minecraft:bowl', 1)
    // 13. opening a book and quill from a stack takes one into the hand
    await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
    await cmd('give Tester minecraft:writable_book 2', 800)
    bot.setQuickBarSlot(0); await sleep(400)
    bot.activateItem(); await sleep(300); bot.deactivateItem(); await sleep(900)
    await expectCount('book and quill: one normal book in the hand', 'entity Tester weapon.mainhand', 'minecraft:writable_book[minecraft:max_stack_size=1]', 1)
    await expectCount('book and quill: the other stays stacked', 'entity Tester container.*', 'minecraft:writable_book[minecraft:max_stack_size=16]', 1)
    // 14. a furnace's fuel slot takes one lava bucket from a stack and gives the rest back
    await cmd('clear Tester')
    await cmd('setblock 3 -60 2 minecraft:furnace{Items:[{Slot:1b,id:"minecraft:lava_bucket",count:3,components:{"minecraft:max_stack_size":16}}]}', 500)
    const furnace = await bot.openFurnace(bot.blockAt(new Vec3(3, -60, 2)))
    await sleep(1000); furnace.close(); await sleep(400)
    await expectCount('furnace: 1 lava bucket left as fuel', 'block 3 -60 2 container.1', 'minecraft:lava_bucket', 1)
    await expectCount('furnace: 2 lava buckets back to the player', 'entity Tester container.*', 'minecraft:lava_bucket', 2)
    // 15. placing a boat, bed, cake and disc, saddling a pig and a totem saving you each take one
    const useOn = async (pos, face) => {
      const target = bot.blockAt(pos)
      await bot.lookAt(target.position.offset(0.5, 1, 0.5), true)
      await bot.activateBlock(target, face || new Vec3(0, 1, 0)).catch(() => {}); await sleep(900)
    }
    const fresh = async (give) => {
      await cmd('clear Tester'); bot.setQuickBarSlot(8); await sleep(300)
      await cmd('fill -3 -60 -3 3 -58 6 minecraft:air'); await cmd('kill @e[type=!minecraft:player]')
      await cmd(`give Tester ${give}`, 800); bot.setQuickBarSlot(0); await sleep(400)
    }
    await fresh('minecraft:oak_boat 3')
    await bot.lookAt(new Vec3(0.5, -61, 3.5), true); await sleep(300)
    bot.activateItem(); await sleep(300); bot.deactivateItem(); await sleep(900)
    await expectCount('placing a boat from a stack of 3 leaves 2', 'entity Tester container.*', 'minecraft:oak_boat', 2)
    await fresh('minecraft:red_bed 3')
    await useOn(new Vec3(0, -61, 2))
    await expectCount('placing a bed from a stack of 3 leaves 2', 'entity Tester container.*', 'minecraft:red_bed', 2)
    await fresh('minecraft:cake 3')
    await useOn(new Vec3(-1, -61, 2))
    await expectCount('placing a cake from a stack of 3 leaves 2', 'entity Tester container.*', 'minecraft:cake', 2)
    await fresh('minecraft:music_disc_cat 3')
    await cmd('setblock 0 -60 2 minecraft:jukebox', 500)
    await useOn(new Vec3(0, -60, 2))
    await expectCount('putting a disc in a jukebox from a stack of 3 leaves 2', 'entity Tester container.*', 'minecraft:music_disc_cat', 2)
    await fresh('minecraft:saddle 3')
    await cmd('summon minecraft:pig 0 -60 1.6 {NoAI:1b}', 1000)
    const pig2 = bot.nearestEntity(e => e.name === 'pig')
    if (pig2) { await bot.lookAt(pig2.position.offset(0, 0.5, 0), true); await bot.activateEntity(pig2).catch(() => {}); await sleep(900) }
    await expectCount('saddling a pig from a stack of 3 leaves 2', 'entity Tester container.*', 'minecraft:saddle', 2)
    await fresh('minecraft:totem_of_undying 3')
    await cmd('effect clear Tester'); await cmd('damage Tester 100 minecraft:generic', 1200)
    await expectCount('a totem saving you uses 1 of 3', 'entity Tester container.*', 'minecraft:totem_of_undying', 2)
    await cmd('fill -3 -60 -3 3 -58 6 minecraft:air'); await cmd('kill @e[type=!minecraft:player]')
  } catch (e) {
    console.log('FAIL bot error: ' + e); fails++
  }
  console.log(`BOT RESULT ${passes}/${passes + fails} passed`)
  bot.quit(); setTimeout(() => process.exit(fails ? 1 : 0), 500)
})
bot.on('kicked', r => { console.log('FAIL kicked: ' + r); process.exit(1) })
bot.on('error', e => { console.log('FAIL error: ' + e); process.exit(1) })
