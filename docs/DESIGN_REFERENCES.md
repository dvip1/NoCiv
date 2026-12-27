# A visual direction for NoCiv

Imagine a player leaning over a table. From their seat they can follow a river from the mountains to a port and see who controls the crossing. Up close they can pick out the warehouses, the boats and a group of soldiers guarding the bridge.

That change of scale is the starting point for NoCiv. Study **physical miniatures** for the world, **cartography** for what stays visible at a distance and **information design** for the decisions a player makes over it.

These are references and questions for design work. The [current interface](DESIGN.md) and [principles for keeping play simple](SIMPLICITY.md) describe what we already use. Colours, typefaces and ornament are still open.

## Start with five references

| Open | Look for | Question for NoCiv |
|---|---|---|
| [Musée des Plans-Reliefs, Toulon](https://museedesplansreliefs.fr/toulon) | The shape of a port, its streets and its defences | Could you recognize a city from its footprint with its name hidden? |
| [Pax Pamir, second edition](https://wehrlegig.com/products/pax-pamir-second-edition) | The photograph of resin blocks and wooden markers on a cloth map | Can you tell landscape, movable pieces and ownership apart before reading a label? |
| [ETH Zürich, relief at different scales](https://ikgrelief.ethz.ch/design/generalization/) | The same summit drawn at several scales | Which details can fade as you zoom out while a mountain pass stays visible? |
| [National Park Service, Unigrid](https://www.nps.gov/subjects/hfc/a-brief-history-of-the-unigrid.htm) | How very different places share a publishing system | What should stay in the same place across a city, a trade and a technology choice? |
| [Otl Aicher and the Munich games](https://www.otlaicher.de/en/articles/the-rainbow-games/) | How signs, pictograms, tickets and posters relate | Could a new contributor draw a resource icon that belongs with the others? |

## Explore by problem

### A city should belong to its landscape

Compare [Mont-Saint-Michel](https://museedesplansreliefs.fr/mont-saint-michel) with [Belle-Île](https://museedesplansreliefs.fr/le-palais-et-la-citadelle-de-belle-ile). Follow the shoreline first, then the streets. The museum also keeps [survey drawings and material studies](https://museedesplansreliefs.fr/ressources-en-ligne). [La France en relief](https://www.google.com/intl/en-GB/culturalinstitute/about/francerelief/) describes taking physical models into 3D.

Look beyond European fortifications. In [paintings of Udaipur](https://asia.si.edu/whats-on/exhibitions/a-splendid-land-paintings-from-royal-udaipur/), look at how the lake, hills and palace fit together. In the [Funaki screens of Kyoto](https://emuseum.nich.go.jp/detail?content_base_id=100318&content_part_id=0&content_pict_id=0&langId=en), follow a street down to individual activities. Browse the [Library of Congress panoramic maps](https://www.loc.gov/collections/panoramic-maps/about-this-collection/) for changing patterns of industry, rail and shipping.

**Try looking at one site in three eras.** What would the settlement keep as it grows? A bend in a road, a quay or an old wall can give the player a point of recognition hundreds of turns later.

### Pieces should read at playing distance

Follow the [6 mm cavalry painting guide](https://rollaone.com/2020/06/09/painting-guide-no-1-6mm-horse-and-gods-own-scale-podcast/) and [Baccus uniform guides](https://www.baccus6mm.com/PaintingGuides/). Look at whole formations first. Which colours, gaps between figures and weapon shapes survive when the picture is small?

For [units](3D_MODELS.md), check whether two armies can be told apart on grass, sand and snow. For [leaders](LEADER_PORTRAITS.md), consider a painted portrait bust from the same collection of miniatures. Leaders need far more facial detail than soldiers seen from above.

### The map should explain a choice

Study [plan oblique relief](https://ikgrelief.ethz.ch/design/plan-oblique-relief/) for the relationship between height and map position, [Swiss relief shading](https://ikgrelief.ethz.ch/history/swiss-style/) for light and colour, and [small-scale relief](https://ikgrelief.ethz.ch/design/small-scales/) for the importance of ridges and drainage.

Compare [Ordnance Survey basemaps](https://www.ordnancesurvey.co.uk/blog/effective-basemaps) and their [design principles](https://docs.os.uk/more-than-maps/geographic-data-visualisation/guide-to-data-visualisation/geodataviz-design-principles). When a worker is selected, the player should be able to see what can be improved. When a soldier is selected, the same ground should make crossings and movement costs easy to find.

### A small set of rules should carry across screens

- **Icons.** Compare the 14 and 22 pixel versions of the [National Park Service pictograms](https://www.nps.gov/maps/web/tools/park-tiles/pictographic-symbols/index.html). Check the smallest size first. A wheat symbol should remain familiar on a tile, in a city and in a trade.
- **Technology tree.** In [Transport for London's line diagram standard](https://content.tfl.gov.uk/tfl-line-diagram-standard.pdf), see sections 5–9 on label size, lines and interchanges. Can a player trace one prerequisite without losing the branch at a crossing?
- **Production.** Study how actions occupy space on the [Wingspan player mats](https://store.stonemaiergames.com/products/wingspan). Explore [Ian O'Toole's design work](https://www.greenhookgames.com/ian-o-toole/) for organizing complex board states.
- **Ownership.** Check what a player can still identify without colour. Shape, placement or an emblem should carry the distinction when two national colours are close.

## Games to inspect for one question at a time

| Games | Question |
|---|---|
| Dorfromantik, Townscaper | How do neighboring pieces form a continuous landscape or street? |
| Tiny Glade, Islanders | What gives similar buildings individual character at a distance? |
| Bad North, [A Token War](https://www.uproomgames.com/creating-the-art-for-a-token-war) | How do pieces stand out from a small, detailed board? |
| Mini Metro, [Into the Breach](https://www.gamedeveloper.com/design/-i-into-the-breach-i-dev-on-ui-design-sacrifice-cool-ideas-for-the-sake-of-clarity-every-time-) | How can a player trace the consequence of an action before committing? |
| Terra Nil | How does the landscape itself show progress? |

## A first test of the direction

For the opening menu, consider a small settlement made with NoCiv's own terrain, buildings and units. Try a still view first. Leave room for the menu, then check whether the settlement has a recognizable shape in a narrow window. A later experiment could show the same location growing across eras.

Judge the idea alongside a real turn. Compare the opening view, a busy map and a diplomacy encounter. Can a player tell where they are, whose pieces they see and what they can do next? Keep the examples that answer those questions. Use original artwork and record sources and licences in [Credits](Credits.md).
