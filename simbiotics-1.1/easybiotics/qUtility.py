from kivy.app import App
from kivy.uix.treeview import TreeView, TreeViewNode
import subprocess
import os
import errno
import time
import signal
import json
import qEasybiotics

global library_full_tree
library_full_tree = {}

def getResultsDirectory():
	return getModelEditorScreen().tree_manager.getEntryDataFrom(getConfigName()+"/results_dir", getModelEditorScreen().master_tree)
	
def getConfigName():
	return getModelEditorScreen().config_file
	
def doSubstitutions(data, to_substitute):
	if isinstance(data, basestring) or isinstance(data, float) or isinstance(data, int):
		return data
		
	if not data:
		return []
		
	for item in data:
		if isinstance(item, basestring) or isinstance(item, float) or isinstance(item, int):
			continue
		the_id = item.get("id")
		the_data = item.get("data")
		
		if the_id in to_substitute.keys():
			item["id"] = to_substitute.get(the_id)
		if the_data in to_substitute.keys():
			if the_id == "module_id":
				continue
			if the_id in getModelEditorScreen().types:
				continue
			item["data"] = to_substitute.get(the_data)
				
		if isinstance(data, list):
			doSubstitutions(the_data, to_substitute)
		
	return data
		
def remove_empty_from_dict(d):
	if type(d) is dict:
		return dict((k, remove_empty_from_dict(v)) for k, v in d.iteritems() if v and remove_empty_from_dict(v))
    #elif type(d) is list:
    #    return [self.remove_empty_from_dict(v) for v in d if v and self.remove_empty_from_dict(v)]
	else:
		if d == None:
			d = []
		return d

def getLibraryTree():
	global library_full_tree
	return library_full_tree
				
def loadLibrary(key, tree, simbiotics_library_file):
	global library_full_tree
	getModelEditorScreen().closeTooltip()
	library_tree_obj, library_full_tree, original_tree = getModelEditorScreen().tree_manager.loadJSONIntoTree(simbiotics_library_file, [], tree, key, "tree_view_button", 1)
	library_full_tree = generateLibraryTemplate(key)
	getUserDefinedModules(key, tree)


def generateLibraryTemplate(key):
	global library_full_tree
	library_items = []
	library_items.append({"id":key,"data": library_full_tree.get("data")})
	library_items.append({"id":"saved","data":[]})
	library_full_tree = {}
	library_full_tree["id"] = "Library"
	library_full_tree["data"] = library_items
	return library_full_tree	
	
def getUserDefinedModules(key, tree):
	loadUserDefinedModules(getUserDefinedModuleFiles(key), tree, key)
		
def getUserDefinedModuleFiles(key):
	directory = qEasybiotics.user_module_dir+key+"/"
	module_files = []
	if not doesDirectoryExist(directory):
		return []
		
	for file in os.listdir(directory):
		if file.endswith(".json"): 
			module_files.append(os.path.join(directory, file))
	
	return module_files
	
def loadUserDefinedModules(module_files, tree, key, data=None):
	global library_full_tree
	if not data:
		data = {}
		
	app = App.get_running_app()
	text = "saved"
	path = text+"/"
	
	## add the 'saved' 
	if len(module_files) == 0:
		return {}
		
	getModelEditorScreen().tree_manager.addNodeToTree(tree, text, "Library/"+text+"/", True, [0.8, 0,95, 0.95, 1])

	## initialise the library 'full' tree
	
	for module_file in module_files:
		display_name = module_file.split("/")[-1].replace(".json","")
		data[display_name] = loadModuleFile(module_file, tree, key, path)
		
	return data

			
def loadModuleFile(module_file, tree, key, path):
	global library_full_tree
	the_key = ""
	the_path = "Library/"+path
	
	with open(module_file) as data_file:
		load_structure = json.load(data_file)
		
		## add the module data to the tree dictionary 
		library_full_tree["data"] = getModelEditorScreen().tree_manager.appendEntryIn(path, load_structure, library_full_tree)
		
		## add the module as a node button on the tree
		text = load_structure.get('id').replace(".json","")
		if text:
			getModelEditorScreen().tree_manager.addNodeToTree(tree, text, the_path, True, [0.8, 0,95, 0.95, 1])


def readListFileAsString(list_file):
	with open(list_file, "r") as data_file:
		value = data_file.read()
		values = value.split("\n")
		return ",".join(values)
		
		
def readListFileInto(list_file, target_list):
	with open(list_file, "r") as data_file:
		value = data_file.read()
		values = value.split("\n")
		for entry in values:
			if len(entry) == 0:
				continue
			target_list.append(entry)
			
def readMapFileInto(map_file, target_map):
	with open(map_file, "r") as data_file:
		value = data_file.read()
		values = value.split("\n")
		for entry in values:
			mapping = entry.split(" -> ")
			if not len(mapping) == 2:
				continue
			target_map[mapping[0]] = mapping[1]
				
def doesDirectoryExist(directory):
	return os.path.isdir(directory)			
	
def mkdir_p(path):
	try:
		os.makedirs(path)
	except OSError as exc:
		if exc.errno == errno.EEXIST and os.path.isdir(path):
			pass
		else:
			raise
			
def addWidget(model_editor, widget, parent=None):
	model_editor.add_widgetmain(widget, parent)

def getModuleIDFor(path, module_name):
	model_editor = getModelEditorScreen()
	return model_editor.resolveModuleTypeName(path, module_name)
	
def isAPopupOtherThanLibrary(model_editor):
	if isLibraryShowing(model_editor):
		return False
	if model_editor.current_popup:
		return True
	return False
	
def isLibraryShowing(model_editor):
	if model_editor:
		if model_editor.current_popup:
			if hasattr(model_editor.current_popup, "popup_id"):
				if model_editor.current_popup.popup_id == "add_module_popup":
					return True
	return False
		
def getModelEditorScreen():
	return App.get_running_app().root.get_screen("model_edit")
	
def getGraphicalEditorScreen():
	return App.get_running_app().root.get_screen("graphical_edit")
		
def isALibraryModule(model_editor, node):
	text = node.text
	if text == model_editor.model_file:
		return False
	if text == model_editor.config_file:
		return False
	
	# EXIT IF THEY'VE CLICK ON THE MAIN 'MODEL' OR 'CONFIG' ROOT NODEs
	if text == "Model" or text == "Config":
		return False
		
	if not hasattr(node, "path"):
		return
		
	path = node.path	
	stop = False		
	if not model_editor.isModelConfigOrARootModule(text, path):
		if text not in model_editor.structures.keys():
			if text  not in model_editor.valid_modules:
				if not text == model_editor.model_file:
					 stop = True
			
		if len(path.split("/")) > 2:
			if path.split("/")[-2] in model_editor.valid_modules:			
				stop = False
	if stop:
		return False
	
	if text in model_editor.valid_modules:
		return False
		
	split_path = path.split("/")
	if len(path.split("/")) > 2:	
		if split_path[-2] == "constants":
			return False
							
	return True


def isFileNameEmpty(filename):
	if not filename:
		return True
	if filename is None:
		return True
	if not isinstance(filename, basestring):
		return True
	if len(filename) == 0:
		return True
	if filename.replace(" ","") == "":
		return True
	if (len(filename.replace(".json","")) == 0) or (filename.replace(".json","").isspace()):
		return True
	return False
		
		
def isLibraryModule(model_editor):
	selected = model_editor.selected
		
	if selected == None:
		return False
            
	if selected.text == model_editor.model_file:
		return False
		
	if not selected.parent_node:
		return False
			
	if selected.parent_node.text == model_editor.model_file:
		return False
		
	# IF THEY CLICKED ON THE CONFIG FILE
	if selected.text == model_editor.config_file:
		return False
	if selected.parent_node.text == model_editor.config_file:
		return False	

    # EXIT IF THEY'VE CLICK ON THE MAIN 'MODEL' OR 'CONFIG' ROOT NODEs
	if selected.text == "Model" or selected.text == "Config":
		return False
		
	# EXIT IF THEY'VE CLICK ON A PERMANENT NODE 
	if not selected.parent_node:
		return False
		
	if selected.text == "conditions" or selected.text == "actions":
		if "behaviours" in selected.path:
			return False
			
	the_text = selected.text
	path = selected.path	
	stop = False		
	if not model_editor.isModelConfigOrARootModule(the_text, path):
		if the_text not in model_editor.structures.keys():
			if the_text not in model_editor.valid_modules:
				if not the_text == model_editor.model_file:
					 stop = True
			
		if len(path.split("/")) > 2:
			if path.split("/")[-2] in model_editor.valid_modules:			
				stop = False
	if stop:
		return False
						
	# IF THEY CLICKED ON ONE OF THE MAIN MODEL NODES (world, behaviours, morphologies etc...)	
	if selected.parent_node.text == model_editor.model_file:
           return False
		
	# EXIT IF THEY'VE CLICK ON A CONSTANT
	if selected.parent_node.text == "constants":
		return False
	return True

def isLibraryModuleOrInnerHub(screen):
	result = False
	if not screen.selected:
		return result
		
	return isLibraryModule(screen) and screen.selected.text not in screen.valid_modules
	
