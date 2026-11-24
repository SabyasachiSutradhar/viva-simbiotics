
from kivy.app import App
class qDescriptionManager(object):
	
	def __init__(self, screen=None):
		if screen:
			self.screen = screen
		self.descriptions = {}
		self.interface_descriptions = {}
		self.detailed = {}
		self.tips = {}
		
	def getAboutInfo(self):
		app = App.get_running_app()
		easybiotics_version = app.getEasybioticsVersion()
		simbiotics_version = app.getSimbioticsVersion()
		return 'Easybiotics '+easybiotics_version+'\nSimbiotics '+simbiotics_version+'\n\nSimbiotics and Easybiotics were developed by Jonathan Naylor during his Computer Science PhD at Newcastle University.\nProject supervisors: Professor Natalio Krasnogor and Dr Harold Fellermann.\n\nSimbiotics is licensed under GPL3.0.\n\nFull details on use and example tutorials can be found on the Simbiotics repository:\n\nhttps://bitbucket.org/simbiotics/simbiotics/wiki/Home\n\nSimbiotics utilises some code from the Cortex3Dp platform:\nfor decomposing the domain volume into subvolumes and scheduling their parallel execution in multi-threaded and multi-cpu environments.\n\nIf you use Easybiotics/Simbiotics in your publications please cite:\n\nJ. Naylor, H. Fellermann, Y. Ding, W.K. Mohammed, N.S. Jakubovics, J. Mukherjee, C.A. Biggs, P.C. Wright, N. Krasnogor Simbiotics: A Multiscale Integrative Platform for 3D Modeling of Bacterial Populations in ACS Synthetic Biology, 6(7):1194-1210, July 2017 \n\nIn bibtex form:\n\n@ARTICLE{Naylor2017,\ntitle = {Simbiotics: A Multiscale Integrative Platform for 3D Modeling of Bacterial Populations},\nauthor = {Naylor, Jonathan and Fellermann, Harold and Ding, Yuchun and Mohammed, Waleed K. and Jakubovics, Nicholas S. and Mukherjee, Joy and Biggs, Catherine A. and Wright, Phillip C. and Krasnogor, Natalio},\nyear = 2017,\ndoi = {10.1021/acssynbio.6b00315},\nmonth = jul,\njournal = {ACS Synthetic Biology},\nvolume = {6},\nnumber = {7},\npages = {1194--1210}}'
		
	#'Simbiotics was initially developed by Jonathan Naylor during his Computer Science PhD at Newcastle University. \\nProject supervisors: Professor Natalio Krasnogor and Dr Harold Fellermann.\\n\\nSimbiotics is licensed under GPL3.0.\\n\\nFull details on use and example tutorials can be found on the Simbiotics repository:\\n\\nhttps://bitbucket.org/simbiotics/simbiotics/wiki/Home\\n\\nSimbiotics utilises some code from the Cortex3Dp platform:\\nfor decomposing the domain volume into subvolumes and scheduling their parallel execution in multi-threaded and multi-cpu environments.'
	def getEditGraphsDescription(self):
		return "Graphs can be defined for use by the live graph plotter. \nTo create a graph click the 'Add' button and select the sampler exporter you wish to plot from. \nYou can set the X and Y columns to plot by selecting the added graph object in this view. \nThese graphs can be rendered real time with the simulation by attaching them to a simulation \nrun (on the Model Editor screen, select on the filebar, 'Run -> Run with live graph plotting'). \nClick on 'more info' to see what the possible values for the editable properties are." 
		
	def getGraphsDescription(self):
		return "To add a live graph to the simulation run, click the '+' button and select a the defined graph (you may attach multiple).\nTo define graphs, go back to the Model Editor screen and select 'Graphs -> Create/edit graph objects' from the file bar."
	
	def getEditParameterSweepDescription(self):
		return "Parameter sweeps can be defined to automate the running of multiple \nsimulations each with a variation in a given parameter. \nTo add a parameter sweep, click the 'Add' button and select the parameter you wish to sweep. \nYou can then set the 'range' and 'interval' of the sweep by selecting the parameter sweep object in this window. \nThese parameter sweeps can be run via attaching them to the simulation (on the Model Editor screen, \nselect on the filebar, 'Run -> Run parameter sweep'). \nClick on 'more info' to see what the possible values for the editable properties are."
		
	def getParameterSweepDescription(self):
		return "To run a parameter sweep, click the '+' button and select a defined parameter sweep (you may attach multiple).\nTo define parameter sweeps, go back to the Model Editor screen and select 'Parameter Sweep -> Create/edit parameter sweep objects' from the file bar .\nEach sweep can be run independently, or combined to search all combinations of the sweeps. \nYou can either generate all of the model files for your own use (by pressing 'Generate model files'), \nor run all the simulations right now.\nSetting 'Run all models in parallel?' to be ON will start all simulations at the same time, and OFF will run them sequentially.\nYou can also set the graphs which are attached in 'Run with live graph plotting' to be plotted."

	def getType(self, module_id):
		if not module_id in self.tips:
			return "text"
		return self.tips[module_id][0]
		
	def getTip(self, module_id):
		if not module_id in self.tips:
			return ""
		return self.tips[module_id][1]
		
	def getDescriptionForInterface(self, info):
		return self.interface_descriptions.get(info)
		
	def loadDefault(self):
		self.loadDefaultDetailed()
		self.loadTips()
		
	## FILEBAR 	
		self.interface_descriptions["Workbench"] = "A project lets you keep a model file, a configuration file, and the related graphs and parameter sweeps you have all in one place."
		self.interface_descriptions["Model"] = "A model lets you represent your biological system and simulate it. A model has series of domains, such as 'world', 'chemicals' and 'species', in which you can define model objects."
		self.interface_descriptions["Config"] = "A configuration file describes the parameters for Simbiotics. "
		self.interface_descriptions["Graphs"] = "Graphs let you plot the data output from a model. "
		self.interface_descriptions["Parameter Sweep"] = "Parameters sweeps let you simulate the same model across a range of parameter values."
		self.interface_descriptions["Run"] = "Model simulations can be run with the options of live graphs/parameter sweeps."
		self.interface_descriptions["Log"] = "Log files show the output and error messages from the Simbiotics platform, as well as the history of simulation runs."
		self.interface_descriptions["Visualisation"] = "The model simulation can be visualised in real-time, or it can be rendered into images and movies after simulation."
		self.interface_descriptions["Settings"] = "Settings such as how much RAM to allocate to the JVM and the interface font size."
		self.interface_descriptions["Help"] = "Explanation of controls and details about Easybiotics and Simbiotics."
	
	## MODEL AND CONFIG	
		self.descriptions["model"] = "Simbiotics model specification, this represents a multicellular model which can be run in Simbiotics. It consists of definitions to describe constructs such as the simulation world size, cellular species and their dynamics, data sampling and events."
		self.descriptions["config"] = "Simbiotics configuration settings, these inform Simbiotics what mode to launch in, and some simulation parameters."
		
		
		
	## WORLD
		self.descriptions["3D_world"] = "Cuboidal simulation domain of dimensions (x, y, z). The space is partitioned into an octree."
		self.descriptions["2D_world"] = "Rectanglular simulation domain of dimensions (x, y). The space is partitioned into a quadtree."
		
		
		
	## BOUNDARIES
		self.descriptions["solid"] = "A solid domain boundary interface which agents such as cells may collide with."
		self.descriptions["cyclical"] = "A cyclical/periodic domain boundary interface which agents such as cells may pass through, re-entering through the opposite domain boundary."
		self.descriptions["no_return"] = "A one way boundary interface which agents such as cells may pass through, upon which they are removed from the simulation."
		
		
	
	## SURFACE PROPERTIES
		self.descriptions["adhesive"] = "An adhesive boundary which cells can adhere to via specific surface structure interactons."
		
		
		
	## FORCES
		self.descriptions["gravity"] = "A downward (negative Y) force which acts on all geometries, representing a gravitational force."
		self.descriptions["collisions"] = "A force which acts on all overlapping cocci morphologies (spherical cells) pushing them apart. This does not consider bacillus (rod-shaped) cells."
		self.descriptions["collisions_extended"] = "A force which acts on all overlapping bacillus morphologies (rod-shaped cells) pushing them apart. This does not consider coccus (spherical) cells."
		self.descriptions["collisions_complete"] = "A force which acts on all overlapping geometries pushing them apart. Works for mixed morphology geometry types (eg. coccus, bacillus...)"
		self.descriptions["collisions_hertzian"] = "A force between neighbouring cocci (spherical cells) based on Hertzian theory."
		self.descriptions["collisions_nonspecific"] = "A force between neighbouring cocci (spherical cells) considering an electrostatic interaction."
		self.descriptions["friction"] = "A force which is proportional and opposite to each geometries velocity, representing a drag force."
		self.descriptions["brownian"] = "A force which pushes each geometry in a random direction with a random magnitude each time step iteration, representing a brownian motion or a random walk"
		self.descriptions["physical_bonds"] = "A force which acts on each physically bonded geometry (eg. cell-cell adhesion), representing their adhesive interaction force. "
		self.descriptions["interactions_force"] = "A force which acts on each physically bonded geometry (eg. cell-cell adhesion), representing their adhesive interaction force. "
		self.descriptions["dlvo"] = "A force acting on all suffuciently close geometries which considers the electrostatic and Van der Waal interaction forces according to DLVO theory."
		
		

	## CHEMICALS
		self.descriptions["chemical"] = "A chemical species which may be either intracellular or extracellular. The parameters only effect extracellular diffusion and degradation."
		self.descriptions["intracellular_only_chemical"] = "A chemical species which may only be intracellular. Diffusion and degradation coefficients do not have an effect."


	## STATES
		self.descriptions["state"] = "A state can be used to represent many types of information, such as a gene, intracellular chemical, or as nodes to be used in a boolean network behaviour module."
		
		
	## LINKS
		self.descriptions["surface_sensor"] = "Sets a set to be true if the cell is contacting a surface - it must be bound to a 'cell_adhesion' behaviour module, and the desired state to be set."
		self.descriptions["state_is_external_concentration"] = "Sets a state to be equal to the extracellular concentration of a chemical - it must be bound to any of the behaviour modules of the desired cell species, the state to be set, and the id of the chemical."
		self.descriptions["state_to_behaviour"] = "Sets a behaviour to be active if a state is true - it must be found to the desired behaviour and state modules."
		self.descriptions["behaviour_to_state"] = "Sets a state to be true if a behaviour is active - it must be found to the desired behaviour and state modules."
		
		
	## CONDITIONS 
		self.descriptions["general_condition"] = "A customisable condition which allows for checking of cell properties."
		self.descriptions["concentration_threshold"] = "Checks a chemical concentration or quantity in relation to a defined threshold value."
		self.descriptions["touched_cell"] = "Checks if the cell is in contact with a cell of a given species."
		self.descriptions["world_time"] = "Checks the amount of simulated time in relation to a defined value."
		self.descriptions["has_interactions"] = "Checks the number of a specific type of interaction in relation to a defined value."
		self.descriptions["concentration_vs_concentration"] = "Checks the concentrations of two chemicals in relation to each other."
		self.descriptions["touched_surface_with"] = "Checks if the cell is in contact with a specific surface property on the simulation boundary."
		
		
	## ACTIONS 
		self.descriptions["change_state"] = "Changes a state to a specific value."
		self.descriptions["new_behaviour"] = "Adds a new behaviour module to a cell."
		self.descriptions["change_colour"] = "Changes the colour of a cell."
		self.descriptions["delayed_action"] = "Executes an action after a given amount of time has passed."
		self.descriptions["kill_cell"] = "Kills a cell."
		self.descriptions["produce_child"] = "Produces a child cell of a given species next to a parent cell."
		self.descriptions["break_interactions"] = "Breaks all interactions (cell-cell adhesion) of a specific type."
		self.descriptions["divide"] = "Make a cell divide (undergo mitosis)."
		self.descriptions["probabilistic_action"] = "Executes an action with some probability."
		self.descriptions["remove_behaviour"] = "Removes a behaviour module from a cell."
		self.descriptions["general_action"] = "A customisable action which allows for modification of cell properties."
		self.descriptions["behaviour_activity"] = "Sets a behaviour module of a cell to be active or not."
		
	## BEHAVIOURS 
		self.descriptions["periodic_action"] = "Executes a list of actions periodically."
		self.descriptions["conjugation"] = "A gene transfer mechanism (horizontal gene transfer) which allows for a gene to be passed on to physically contacting cells."
		self.descriptions["non_specific"] = "Non specific (electrostatic) interactions with neighbouring cells, modelling electrostatic repulsion."
		self.descriptions["sbml"] = "Intracellular dynamics specified as an SBML model."
		self.descriptions["gillespie"] = "Intracellular dynamics specified as a Gillespie stochastic model."
		self.descriptions["cell_adhesion"] = "Cell surface interactions such as adhesion through receptor/adhesins."
		self.descriptions["mitosis"] = "Cell division occurs upon reaching twice its original mass."
		self.descriptions["constant_growth"] = "Coccus cell growth occurs assuming a constant nutrient supply. Growth causes the coccus (spherical) cell to grow in radius, biomass density remains constant."
		self.descriptions["constant_capsular_growth"] = "Bacillus cell growth occurs assuming a constant nutrient supply. Growth causes to bacillus (rod-shaped) cell to grow in length, biomass density remains constant. The cell divide upon reaching twice its original length."
		self.descriptions["trigger"] = "A conditional action for an agent, such as differentiating upon some environmental and internal criteria being reached."
		self.descriptions["eps_secretion"] = "Secretes EPS (extracellular polyermeric substance) represented as a spherical particle."
		self.descriptions["differential_equations"] = "Intracellular dynamics specified as differential equations."
		self.descriptions["chemotaxis"] = "Cells sense and move towards a given extracellular chemical signal."
		self.descriptions["toxicity"] = "Kills a cell if the concentration of an extracellular chemical surrounding the cell is over a threshold."
		self.descriptions["membrane"] = "Membrane transport mechanisms allow for the passive (osmotic) and active (against the gradient) chemical transport between the extracellular space and inside the cell."
		self.descriptions["random_walk"] = "Cell motility, performing a random walk through the extracellular space."
		self.descriptions["pressure_death"] = "Kills a cell if the physical pressure it experiences is over a threshold."
		self.descriptions["reporter"] = "Colours a cell based on the concentration of an intracellular chemical."
		self.descriptions["run_tumble"] = "Cell motility based on flagellar dynamics, the cell goes through phases of either running (moving forward) and tumbling (rotating in place)."
		self.descriptions["boolean_grn"] = "Intracellular dynamics specified as a boolean network of interacting states."
		
		
		
		
	## MORPHOLOGIES	
		self.descriptions["coccus"] = "A spherical (coccus) morphology. This is the geometric representation of a cell soma."
		self.descriptions["bacillus"] = "A rod-shaped/capsular (bacillus) morphology. This is the geometric representation of a cell soma."
		
		
		
	## SPECIES	
		self.descriptions["eps"] = "A extracellular polymeric substance (EPS) species. EPS is represented as a sphere and can interact physically with other agents such as cells."
		self.descriptions["cell"] = "A cellular species such as a species of bacteria. This is where the cell morphology, intracellular dynamics and interactions are attached to represent species behaviour."
		
		
		
	## INTERACTIONS
		self.descriptions["specific_interaction"] = "An interaction between two specific surface structures on two contacting cells."
		
		
		
	## INTERACTION MECHANISMS
		self.descriptions["spring_mechanism"] = "Model a cell-cell adhesive interaction as a spring."
		
		
		
	## DEVICES	
		self.descriptions["bactostat"] = "Influx of bacteria entering the simulation at a given boundary interface."
		self.descriptions["chemostat"] = "Influx or outflux of chemicals entering the simulation at a given boundary interface."
		self.descriptions["camera"] = "Record the simulation."
		self.descriptions["chemical_source"] = "Influx of chemicals entering the simulation at a given point."
		self.descriptions["chemical_sink"] = "Outflux of chemicals at a given point."
		self.descriptions["chemical_pool"] = "A static chemical concentration or amount at a given point."
		
		
		
	## SCHEDULES
		self.descriptions["save_and_exit"] = "Save all exporter data to file and stop the simulation after a given amount of simulated time has elapsed."
		self.descriptions["export_periodically"] = "Make all exporters write their data to file periodically."
		self.descriptions["pipette_event"] = "Schedule an event where a given amount of a chemical is added to the simulation world at a certain position and time."
		self.descriptions["camera_rotate"] = "Sets the cuboidal simulation domain to rotate in the visualisation view."
		self.descriptions["camera_pan"] = "Sets the cuboidal simulation domain to pan across the visualisation view."
	
	
	
	## INITIAL CONDITIONS
		self.descriptions["initial_population"] = "Create an initial population of a cellular species."
		self.descriptions["initial_cell_position"] = "Create a cell of a given type at a given position."
		self.descriptions["initial_grid_of_cells"] = "Create cells of a given species in a grid structure."
		self.descriptions["initial_population_image"] = "Create an initial population of a cellular species in the spatial configuration encoded in an image file."
		self.descriptions["initial_chemical_quantity"] = "Create an initial quantity of a chemical species at a given position."
		self.descriptions["initial_chemical_concentration"] = "Create an initial concentration of a chemical species at a given position."
		self.descriptions["initial_chemical_quantity_everywhere"] = "Create an initial quanity of a chemical species in all voxels of the simulation."
		self.descriptions["initial_chemical_concentration_everywhere"] = "Create an initial concentration of a chemical species in all voxels of the simulation."
		self.descriptions["initial_cell_state_activity"] = "Set a specific state of a cellular species to active or not."
		self.descriptions["initial_population_in_area"] = "Create a population of cells in an area."
		self.descriptions["initial_intracellular_chemical_quantity"] = "Set the intracellular quantity of a chemical in a cellular species to be an initial value."
	
	
	
	## EXPORTERS
		self.descriptions["sampler"] = "Take samples of the model state periodically. Many samples can be defined inside a single sampler."
		self.descriptions["grid_sampler"] = "Take spatially distributed samples of the model state periodically."
		self.descriptions["geometry_image"] = "Take an 'image' of all agent geometry positions (such as cells) periodically."
		self.descriptions["orientation"] = "Records the orientation of bacillus (rod-shaped) cells."
		self.descriptions["timers"] = "Records the timer durations (time spent solving physical motion, chemical reactions, rendering) to file."
		self.descriptions["microsensor"] = "Records the concentration of a chemical at a specific location."
		
		
		
	## DOMAINS 
		self.descriptions["world"] = "The simulation domain is the 'world' in which all agents (such as cells) and chemicals exist. The domain has to be cuboidal and can be 2D or 3D. "
		self.descriptions["boundaries"] = "The boundaries of the simulation domain describe what occurs when agent/chemicals are at the edge of the simulation domain."
		self.descriptions["surface_properties"] = "Surface properties may be attached to certain boundaries, and can be used for interactions with cellular agents."
		self.descriptions["forces"] = "Forces can be set to act on agents to describe effects such as the frictional (drag) force they experience. "
		self.descriptions["chemicals"] = "Chemicals can exist in the extracellular and intracellular spaces, and may diffuse across the extracellular space and through cell membranes."
		self.descriptions["interactions"] = "Interactions between two agents can be defined, describing dynamics such as cell adhesion through receptor-adhesin/electrostatic interactions."
		self.descriptions["interaction_mechanisms"] = "Each interaction may have a unique mechanism of action, for example modelling two adhered cells as being connected by a spring."
		self.descriptions["morphologies"] = "Cells are represented as geometric entities in the simulation, such as cocci (spherical) or bacillus (rod-shaped)."
		self.descriptions["states"] = "Cells can have a set of states for intracellular logic and property representation."
		self.descriptions["links"] = "Cell components such as states and behaviour modules can be linked to create dynamic behaviour such as differentiation and decision making."
		self.descriptions["behaviours"] = "Cells can have many dynamics such as gene regulation, nutrient-based growth and motility. Behaviour modules are defined here and then attached to a the desired species modules."
		self.descriptions["species"] = "Agents are entities in the simulation such as cells, and each species can have unique behaviour and geometric representation."
		self.descriptions["devices"] = "Devices are a virtual lab equipment to interact with the simulation in real-time."
		self.descriptions["initial_conditions"] = "The initial state of the simulation can be set to describe factors such as initial spatial distribution of cells and chemicals."
		self.descriptions["exporters"] = "Data collection of the simulation state sampling properties such as cell number, spatially distributed gene expression and image exporting."
		self.descriptions["schedules"] = "Schedules are virtual lab protocols, such as periodic activities including pipetting of chemicals and cells."
		self.descriptions["constants"] = "Constants for the simulation platform such as the integration time step."
		self.descriptions["actions"] = "Actions are event-based functions which agents such as cells can use. Actions can be applied in a Trigger behaviour module and chained together to create delayed or probabilistic actions."
		self.descriptions["conditions"] = "Conditions are logical propositions (yes/no queries) on some property(s) of an agent. Conditions may may be used in a Trigger behaviour module to define event-driven behaviour."
		self.descriptions["drawers"] = "Drawers can be defined to render custom visualisations in the Simbiotics simulation GUI."
		
		
		
	## MODULE IDS 
		self.descriptions["morphology_id"] = "Morphology identifier"
		self.descriptions["link_id"] = "Link identifier"
		self.descriptions["state_id"] = "State identifier"
		self.descriptions["species_id"] = "Cellular species identifier"
		self.descriptions["chemical_id"] = "Chemical species identifier"
		self.descriptions["property_id"] = "Property identifier"
		self.descriptions["mechanism_id"] = "Interaction mechanism identifier"
		self.descriptions["interaction_id"] = "Interaction identifier"
		self.descriptions["device_id"] = "Device identifier"
		self.descriptions["exporter_id"] = "Exporter identifier"
		self.descriptions["partner_a"] = "Binding site indentifier"
		self.descriptions["partner_b"] = "Binding site indentifier"
		self.descriptions["surface_structure"] = "Binding site indentifier"
		
		
		
	## MODULE PROPERTIES 
		self.descriptions["world_x"] = "The length of the simulation domain along the X axis"
		self.descriptions["world_y"] = "The length of the simulation domain along the Y axis"
		self.descriptions["world_z"] = "The length of the simulation domain along the Z axis"
		
		self.descriptions["axis"] = "An axis of the simulation domain (X, Y, Z)"
		self.descriptions["axis_face"] = "The face of a simulation domain axis (MIN, MAX)"
		
		self.descriptions["length"] = "The length of a geometric object, such as the length of a bacillus cell"
		self.descriptions["radius"] = "The radius of a geometic object, such as the radius of a coccus or bacillus cell"
		
		self.descriptions["spring_constant"] = "The coefficient used in the Hookian spring calculation"
		self.descriptions["spring_offset"] = "A factor (0-1) which sets two physically interacting cells (cells attached by a spring) to rest with an offset. Where 0 is no offset."
		self.descriptions["extension_percentange"] = "A factor (0-1) which sets the maximum extension of the spring before it breaks. Where 0.5 sets the spring to break upon 150% of its original size."
		
		self.descriptions["diffusion_constant"] = "The coefficient of diffusion used in the extracellular diffusion calculations"
		self.descriptions["degradation_constant"] = "The coefficient of degradation used in the extracellular degradation calculations (it is not used for degradation intracellular chemicals, which must be set by an intracellular behaviour module"
		self.descriptions["diffusable"] = "Whether a chemical species is diffusable in the extracellular space. If false then the chemical may only exist in the intracellular space. True sets that the chemical may be either intracellular or extracellular."
		
		self.descriptions["friction_constant"] = "The coefficient used in the friction (drag force) calculation"
		self.descriptions["brownian_constant"] = "The coefficient used in the brownian motion calculation"
		self.descriptions["gravity_constant"] = "The coefficient used in the gravity calculation"
		self.descriptions["max_range"] = "The maximum search range for collision/interaction partners (Search range is calculated by this factor multiplied by the cell's radius)"		
		
		
		
	## CONFIGURATION
		self.descriptions["simple_workers"] = "The number of simple worker threads for the simulation (if unsure, leave at 1)"		
		self.descriptions["complex_workers"] = "The number of complex worker threads for the simulation (the number of CPU cores to use)"
		self.descriptions["partition_depth"] = "The number of times to divide the domain into subcompartments, where each compartment can then be solved on a different server."
		self.descriptions["slot_resolution"] = "The number of slots in each partition. For example the default value of 30 sets there to be 30*30*30 slots within each domain partition. Slots are used for calculating agent collision neighbours."
		self.descriptions["view_width"] = "The width (in pixels) of the live simulation GUI"
		self.descriptions["view_height"] = "The height (in pixels) of the live simulation GUI"
		self.descriptions["load_sbml"] = "Set whether to load SBML dependecies"
		self.descriptions["gui"] = "Set whether to load live simulation GUI"
		self.descriptions["parallel"] = "Whether to schedule simulation execution for multi-thread and multi-cpu environments"
		self.descriptions["verlet_update"] = "The number of simulation iterations before recalculating agent neighbours (used for collisions and interactions)"
		self.descriptions["balance_round"] = "The number of simulation iterations before recalculating simulation domain partitioning."
		self.descriptions["node_depth"] = "The number of times to divide the simulation domain into subvolume voxels for calculating extracellular distributions of chemicals. For 3D worlds the the domain is divided into an octree, and for 2D it is divided into a quadtree. For example a depth of 3 for a 3D world creates 512 voxels (8^3), and for a 2D world creates 64 voxels (4^3)"
		self.descriptions["grid_depth"] = "The number of times to divide the simulation domain into subvolume voxels for calculating extracellular distributions of chemicals. For 3D worlds the the domain is divided into an octree, and for 2D it is divided into a quadtree. For example a depth of 3 for a 3D world creates 512 voxels (8^3), and for a 2D world creates 64 voxels (4^3)"
		self.descriptions["max_nodes_per_pm"] = "The maximum number of agents (such as cells) in a partition before dividing the volume into subpartitions"
		self.descriptions["model_file"] = "The full path to model file to be simulated. This only works when launching Simbiotics manually from command-line."
		self.descriptions["launch_mode"] = "The Simbiotics launch mode"
		self.descriptions["extracellular_diffusion"] = "Set whether to solve extracellular diffusion in the simulation"
		self.descriptions["slot_resolution"] = "The number of slots in each partition. For example the default value of 30 sets there to be 30*30*30 slots within each domain partition. Slots are used for calculating agent collision neighbours."
		
	def loadTips(self):
		self.tips["world_x"] = ["decimal", "The world size along the x axis"]
		self.tips["world_y"] = ["decimal", "The world size along the y axis"]
		self.tips["world_z"] = ["decimal", "The world size along the z axis"]
		self.tips["population"] = ["integer", "Number of cells"]
		self.tips["mechanism_id"] = ["text", "The unique ID of the mechanism"]
		
	def loadDefaultDetailed(self):
		self.detailed["chemical"] = "'diffusion_constant'\nThe extracellular diffusion coefficient\n\n'degradation_constant'\nThe extracellular degradation coefficient\n"
		
		
	def getDetailed(self, module_id, module_name=None):
		return self.detailed.get(module_id)
		
	def getDescription(self, module_id):
		return self.descriptions.get(module_id)

	def getWalkthroughDescription(self, part_id):
		if part_id == "part1":
			return "This is part one, it's this long, and is going to take up quite a bit of text - hopefully with some formatting.\n\nIt should be very obvious what the user has to do."
		if part_id == "part2":
			return "This is part two\n\n, it's this long, and is going to take up quite a bit of text - hopefully with some formatting.\n\nIt should be very obvious what the user has to do."
		return "There's nothing here right now"
