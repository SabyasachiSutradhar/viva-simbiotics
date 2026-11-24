import matplotlib.pyplot as plt
import matplotlib.animation as animation
import subprocess
import os
import time
import pandas as pd
from matplotlib import style
import matplotlib
from multiprocessing import Process
from collections import OrderedDict
from kivy.uix.image import Image
from kivy.app import App
from kivy.base import runTouchApp
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.checkbox import CheckBox
from kivy.properties import ObjectProperty, StringProperty
from kivy.core.window import Window
from kivy.uix.popup import Popup
from kivy.uix.textinput import TextInput
from kivy.uix.screenmanager import ScreenManager, Screen, FadeTransition
from kivy.base import EventLoop 
from kivy.uix.scrollview import ScrollView
from kivy.uix.gridlayout import GridLayout
from kivy.uix.widget import Widget
from kivy.uix.treeview import TreeView, TreeViewNode
from kivy.uix.treeview import TreeViewLabel
from kivy.uix.button import Button
from kivy.uix.floatlayout import FloatLayout
from kivy.uix.bubble import Bubble
from kivy.uix.label import Label
from kivy.config import Config
from kivy.uix.filechooser import FileChooserListView
from kivy.uix.dropdown import DropDown
from kivy.uix.actionbar import ActionButton
from kivy.graphics import Color, Rectangle
from kivy.uix.spinner import Spinner
from kivy.uix.switch import Switch
from kivy.adapters.simplelistadapter import SimpleListAdapter
from kivy.uix.listview import ListView
from kivy.adapters.listadapter import ListAdapter
from kivy.properties import ObjectProperty
from kivy.uix.listview import ListItemButton
from kivy.uix.slider import Slider
from kivy.properties import NumericProperty
from kivy.properties import ListProperty
from kivy.clock import Clock, mainthread

from qWidgets import *
from qGrapher import *
from qTreeWidgets import *
from qOtherscreens import *
from qTutorial import *
from qColourManager import *
from qDescriptionManager import *
from qImageManager import *
from qSimulator import Simbiotics
from qParameterSweeper import *
from qGraphManager import *
from qWorkbenchManager import *
from qTreeManager import *
from qPopupManager import *
from qModelManager import *
from qConfigManager import *
from qDisplayManager import *
from qKeyboardManager import *
from qPerformanceMonitor import *
from qEventManager import *
from qSearchManager import *
from qModuleManager import *
from qGraphicalEditScreen import *
import qEventManager
import qWizard
from qWizard import *

import qUtility

from ast import literal_eval
import subprocess
import time
import random
import os
import threading
import json
import glob
import copy
from ParameterSweepObject import ParameterSweepObject

global simbiotics
global simbiotics_library_file
global simbiotics_root
global qUtility

import qEasybiotics

simbiotics_root = os.getcwd()
simbiotics_library_file = qEasybiotics.simbiotics_library_file
module_types_file = qEasybiotics.module_types_file
static_properties_file = qEasybiotics.static_properties_file
valid_operators_file = qEasybiotics.valid_operators_file
valid_relations_file = qEasybiotics.valid_relations_file
valid_transitions_file = qEasybiotics.valid_transitions_file

        
class ModelEditScreen(Screen):
	
	library_file = simbiotics_library_file
	
	## path to the simbiotics library
	library_path = qEasybiotics.library_path
    
    ## examples path
	examples_dir = qEasybiotics.examples_dir
	example_benches_dir = qEasybiotics.example_benches_dir
    
    ## workbench (project) directories
	workbench_dir = qEasybiotics.default_workbench_dir
	workbench_file = qEasybiotics.default_workbench_file
    
    ## graphs directories
	current_graphs_dir = qEasybiotics.graphs_dir
	current_graphs_file = ""
    
    ## parameter sweep directories
	current_parameter_sweep_dir = qEasybiotics.parameter_sweep_dir
	current_parameter_sweep_file = ""
    
	parameter_sweep_results_dir = StringProperty(qEasybiotics.parameter_sweep_results_dir)
    
    ## model file
	model_dir = qEasybiotics.default_model_dir
	model_file = qEasybiotics.default_model_file
    
    ## config file
	config_dir = qEasybiotics.default_config_dir
	config_file = qEasybiotics.default_config_file
    
    ## log files
	simulation_log_file = qEasybiotics.simulation_log_file
    
	image = qImageManager.easybiotics_logo
    
	def getImage(self):
		the_image = self.image
		return the_image
    ## jvm settings
	xms = 1024
	xmx = 4096
    
    ## modelling trees
	master_tree = {}
	model_tree = {}
	config_tree = {}
    
    ## selected tree node
	selected = None 
    
	checkboxes = {}
	checkboxes["check_overwrite"] = False		
	search_box = None
	yes_selection = None
	highlight = None
    
	save_functions = {}
	save_targets = {}
	save_targets["bench"] = True
	save_targets["config"] = True
	save_targets["model"] = True
	save_targets["graphs"] = True
	save_targets["sweeps"] = True
	save_targets["check_overwrite"] = False
    
	stored_model_file = ""
	stored_model_dir = ""
   
    
    ## LOAD THE SIMBIOTICS LIBRARY
	with open(simbiotics_library_file) as data_file:
		library_tree = json.load(data_file)
        
    ## LOAD THE MODULE TYPES
	with open(module_types_file) as data_file:
		types_tree = json.load(data_file)

	## LOAD THE STATIC PROPERTIES
	static_properties = qUtility.readListFileAsString(static_properties_file)

	## LOAD THE VALID OPERATORS
	valid_operators = qUtility.readListFileAsString(valid_operators_file)

	## LOAD THE VALID RELATIONS
	valid_relations = qUtility.readListFileAsString(valid_relations_file)
	
	## LOAD THE VALID TRANSITIONS
	valid_transitions = qUtility.readListFileAsString(valid_transitions_file)
	
	full_path = ""
	edited = {}
	current_popup = None
	current_template = None
	current_id = ""
	inner_template = None
	the_axis = ""
	the_axis_face = ""
	boundary_id = ""
	target_node = None
	attachment_info = None
	description_image = StringProperty(qImageManager.easybiotics_image)
	example_models = None
	config_data = None
	last_action = None
	tooltip = None
		
	errors = {}
	error_notifier_on = False	
		
	buffer_definition_type = None
	buffer_module_data = None
	buffer_dependencies = None
    
	list_adapter = None
	list_view = None
	inner_list_adapter = None
	inner_list_view = None
	attached_list_adapter = None
	attached_graph_list_adapter = None
	attached_list_view  = None
	attached_list_graph_view  = None
    

	valid_modules = []
	qUtility.readListFileInto(qEasybiotics.file_valid_modules, valid_modules)
	
	structures = {}
	qUtility.readMapFileInto(qEasybiotics.file_structure_bindings, structures)
					
	parents = {}
	qUtility.readMapFileInto(qEasybiotics.file_domain_bindings, parents)
	
	types = {}
	qUtility.readMapFileInto(qEasybiotics.file_type_bindings, types)
    
	id_map = {}
	qUtility.readMapFileInto(qEasybiotics.file_domain_id_bindings, id_map)
    
	def isARootModule(self, module_id, path):
		if not self.model_tree:
			return False
		if not self.model_tree.get('data'):
			return False
		for entry in self.model_tree.get('data'):
			if module_id == entry.get('id'):
				if module_id == "conditions" or module_id == "actions":
					if "behaviours" in path:
						return False
				return True
		return False
				
	def __init__(self, *args, **kwargs):
		super(Screen, self).__init__(*args, **kwargs)
		self.reset()
		self.defineSaveFunctions()
        
		
		
		self.keyboard_manager = qKeyboardManager(self)
		self.performance_monitor = qPerformanceMonitor(self)
		self.wizard = qWizard()
		qEventManager.createEventThread()
		self.display_manager.createRenderThread()
        
		self._keyboard = Window.request_keyboard(self.keyboard_manager._keyboard_closed, self, 'text')
		self._keyboard.bind(on_key_down=self.keyboard_manager._on_keyboard_down)
		self._keyboard.bind(on_key_up=self.keyboard_manager._on_keyboard_up)
	
		
	def displayInfo(self):
		self.display_manager.displayInfo()
			
	def defineSaveFunctions(self):
		self.save_functions = {}
		self.save_functions["bench"] = self.saveCurrentWorkbench
		self.save_functions["model"] = self.saveCurrentModel
		self.save_functions["config"] = self.saveCurrentConfig
		self.save_functions["graphs"] = self.saveCurrentGraphs
		self.save_functions["sweeps"] = self.saveCurrentSweeps
			
	def reset(self):
		self.resetBench()
		self.workbench_manager = qWorkbenchManager(self)
        
	def resetBench(self):
		self.module_manager = qModuleManager(self)
		self.model_manager = qModelManager(self)
		self.config_manager = qConfigManager(self)
		self.display_manager = qDisplayManager(self)
		self.parameter_sweeper = qParameterSweeper(self)
		self.graph_manager = qGraphManager(self)
		self.colour_manager = qColourManager(self)
		self.colour_manager.loadDefault()
		self.description_manager = qDescriptionManager(self)
		self.description_manager.loadDefault()
		self.image_manager = qImageManager(self)
		self.image_manager.loadDefault()
		self.tree_manager = qTreeManager(self)
		self.popup_manager = qPopupManager(self)
		self.search_manager = qSearchManager(self)
		self.module_names = {}
        	    
	def refresh(self):
		self.parameter_sweeper.refresh()
		self.graph_manager.refresh()
		self.generateNewModel(qEasybiotics.default_model_name, qEasybiotics.default_model_dir)
		self.generateNewConfig(qEasybiotics.default_config_name, qEasybiotics.default_config_dir)
		
    ## entry to model editor
	def load(self, model_file=None, new_model_file=None, model_dir=None, new_model_dir=None, config_file=None, new_config_file=None, config_dir=None, new_config_dir=None):
		self.closePopup()
		self.ensureScreen()
		self.generateAndRenderModel(model_file, new_model_file, model_dir, new_model_dir)
		self.generateAndRenderConfig(config_file, new_config_file, config_dir, new_config_dir)
		self.generateMasterTree()
        
    ## set the screen   
	def ensureScreen(self):
		app = App.get_running_app()        
		app.root.current = 'model_edit' # ensure current screen is the model edit screen
		self.displayInfo()
		self.search_input.func = self.open_popup
		self.search_input.args = "Search"
        
	def generateAndRenderModel(self, model_file, new_model_file, model_dir, new_model_dir):
		if not model_file:
			model_file = self.default_model_file
		if not model_dir:
			model_dir = self.default_model_dir
			
		self.model_file = model_file
		self.model_dir = model_dir
		self.generateModel(new_model_file)
		self.model_file = new_model_file
		self.model_dir = new_model_dir
		self.renderModel() 
         
	def generateModel(self, new_model_file=None):
		the_file = self.model_dir+self.model_file
		self.model_tree = self.tree_manager.generateTree(the_file)
		if isinstance(self.model_tree, bool):
			alert = AlertPopup()
			alert.size_hint = (0.8, 0.2)
			alert.the_text.text = "Could not load the model ["+str(the_file)+"] - it's probably malformed"
			alert.open()
			return
			
		self.model_tree["id"] = self.model_file
		if new_model_file:
			self.model_tree["id"] = new_model_file
    
	def generateNewModel(self, new_model_file, new_model_dir):
		self.ensureScreen()
		self.generateAndRenderModel(qEasybiotics.model_template_file, new_model_file, qEasybiotics.templates_dir, new_model_dir)
		self.model_file = new_model_file
		self.model_dir = new_model_dir
		self.generateMasterTree()	
		data = {}
		data["item_type"] = "model"
		data["life_span"] = 1
		qEventManager.postEvent(Event("new_model", "notification", "created", data))
                       
	def generateNewConfigIfNotThere(self):
		if not self.config_tree:
			self.generateNewConfig()
		
		
	def generateNewConfig(self, new_config_file=qEasybiotics.default_config_name, new_config_dir=qEasybiotics.default_config_dir):
		self.generateAndRenderConfig(qEasybiotics.config_template_file, new_config_file, qEasybiotics.templates_dir, new_config_dir)
		self.config_file = new_config_file
		self.config_dir = new_config_dir
		self.generateMasterTree()
        	                   
	def generateAndRenderConfig(self, config_file, new_config_file, config_dir, new_config_dir):
		self.config_file = config_file
		self.config_dir = config_dir
		self.generateConfig(new_config_file)
		self.config_file = new_config_file
		self.config_dir = new_config_dir
		self.renderConfig()
    	
	def generateConfig(self, new_config_file=None):
		self.config_tree["id"] = self.config_file
		if new_config_file:
			self.config_tree["id"] = new_config_file
		self.config_data = self.generateConfigInnerTree(self.config_file, self.config_dir)
		self.config_tree["data"] = self.config_data
    
	def generateConfigInnerTree(self, config_file, config_dir):
		return self.tree_manager.generateTree(config_dir+config_file)

        	    
	def generateMasterTree(self):
		#self.generateNewConfigIfNotThere()
		if self.config_data:
			self.formatConfigTree(self.config_data, self.config_file)
		self.master_tree = {}
		self.master_tree["id"] = "master"
		self.master_tree["data"] = []
		self.master_tree["data"].append(self.model_tree)
		self.master_tree["data"].append(self.config_tree)
	
    ## Function which turns the config map data into a list for the config tree 'data' slot        
	def formatConfigTree(self, config_tree, file_name):
		config_data = []
		for key, val in config_tree.iteritems():
			if isinstance(val, basestring):
				val = val.encode("utf-8")
			config_data.append({"id": key.encode("utf-8"), "data": val})
        
		self.config_tree = {}
		self.config_tree["id"] = file_name
		self.config_tree["data"] = config_data
			               
	def renderModel(self):
		self.cleanModelGraphicalTree()
		self.tree_manager.populateTreeRecursively(self.ids.model_tree, None, self.model_tree)    
         
	def renderConfig(self):
		self.cleanConfigGraphicalTree()
		self.tree_manager.populateTreeNotRecursive(self.ids.library_tree, None, self.config_tree)        		
    
	def cleanBothTrees(self):
		self.model_tree = {}
		self.config_tree = {}
		self.cleanModelGraphicalTree()
		self.cleanConfigGraphicalTree()
            
	def cleanModelGraphicalTree(self):
		app = App.get_running_app()
		the_model_tree = app.root.get_screen("model_edit").ids.model_tree
		for node in the_model_tree.iterate_all_nodes():
			the_model_tree.remove_node(node)
            		
	def cleanConfigGraphicalTree(self):
		app = App.get_running_app()
		the_config_tree = app.root.get_screen("model_edit").ids.library_tree
		for node in the_config_tree.iterate_all_nodes():
			the_config_tree.remove_node(node)
        
	open_nodes = []
	def refreshTree(self, close_popup=True):
		selected = None
		self.open_nodes = []
		if self.current_popup:
			if close_popup:
				self.current_popup.dismiss() 
			else:
				selected = self.selected ## store which node was selected

		app = App.get_running_app()
		the_model_tree = app.root.get_screen("model_edit").ids.model_tree
		for node in the_model_tree.iterate_all_nodes():
			if node.is_open:
				self.open_nodes.append(node.text)

		self.renderModel()
		self.renderConfig()
        
		if selected:
			self.selected = selected ## reload the selected node
	
	def reloadTrees(self, close_popup=True):
		selected = None
		self.open_nodes = []
		if self.current_popup:
			if close_popup:
				self.current_popup.dismiss() 
			else:
				selected = self.selected ## store which node was selected

		app = App.get_running_app()
		the_model_tree = app.root.get_screen("model_edit").ids.model_tree
		for node in the_model_tree.iterate_all_nodes():
			if node.is_open:
				self.open_nodes.append(node.text)

		self.saveCurrentModel(True)
		self.saveCurrentConfig(True)
		model_file = self.model_file
		model_dir = self.model_dir
		config_file = self.config_file
		config_dir = self.config_dir
		self.generateAndRenderModel(model_file, model_file, model_dir, model_dir)
		self.generateAndRenderConfig(config_file, config_file, config_dir, config_dir)
        
		if selected:
			self.selected = selected ## reload the selected node
			
    #######################################################
    ######			UTILITY 						#######  
    #######################################################
    		
	def generateFullModelPath(self):
		return self.model_dir+self.model_file
		
	def generateFullConfigPath(self):
		return self.config_dir+self.config_file
    		
	def browse(self, the_target):
		the_popup = CustomPopup()
		the_popup.open()
		CustomPopup.target = the_target
      
	def browse_folder(self, the_target, the_dir=None):
		the_popup = CustomPopup()
		the_popup.open()
		CustomPopup.target = the_target
		if the_dir:	  
			CustomPopup.the_dir = the_dir 
	
	def browse_files(self, the_target):
		the_popup = BrowsePopup()
		BrowsePopup.target = the_target
		the_popup.open()
			
	def isModelConfigOrARootModule(self, module_id, full_path):
		
		## if this is a top level node (behaviours, morphologies etc...), exit
		if self.isARootModule(module_id, full_path):
			return True
		
		## if we've selected the model file or config, exit
		if self.isModelOrConfig(module_id, full_path):
			return True
		return False
				
	def isModelOrConfig(self, module_id, full_path):

		## if we've selected the model file, exit
		if self.model_file == full_path:
			return True
			
		## if it's a config item that's selected, exit
		if self.config_file in full_path:
			return True
			
		return False
  
	@mainthread
	def openGraphicalEditor(self):
		app = App.get_running_app()
		app.root.current = 'graphical_edit'
		graphical = app.root.get_screen("graphical_edit")
		graphical.initialise()
		graphical.loadModelGraphically(self.master_tree, self.model_edit_tree_obj)
		qEventManager.clearEvents()
		
		
	def goBackHome(self):
		app = App.get_running_app()
		app.root.current = 'simbiotics'			
		qEventManager.clearEvents()
		
	@mainthread
	def closeDialog(self, root):
		if qUtility.isLibraryShowing(self):
			self.current_popup.grid.remove_widget(root)
		else:
			self.remove_widget(root)
		if root == self.search_box:
			self.search_box = None

	@mainthread
	def postEvent(self, data):
		cmd = data.get('cmd')
		qEventManager.postEvent(Event("adding_module_popup", "notification", cmd, {"life_span":1}))	
	
	@mainthread
	def openSearch(self, data, popup=None):		
		self.search_manager.openSearch(data, popup)
	
	@mainthread
	def closeSearchBox(self):
		self.search_manager.closeSearchBox()

	@mainthread					
	def pressedEscape(self):
		if self.current_popup:
			if self.search_box:
				self.closeSearchBox()
				return
			self.current_popup.dismiss()
			self.current_popup = None
		self.closeSearchBox()
		self.stopSimulations(True)
		self.display_manager.defocus()
		self.closeTooltip()
		
		
	@mainthread					
	def add_widgetmain(self, widget, parent=None):
		if parent:
			parent.add_widget(widget)
		else:
			self.add_widget(widget)
		
    #######################################################
    ######			NAVIGATION						#######
    #######################################################

	@mainthread
	def navigateWithEnter(self, cmd, cmd_data):
		
		self.closeTooltip()
	
		## navigate search box
		if self.search_box:		
			self.search_manager.navigateWithEnter(cmd, cmd_data)
			return
		
		## if there's a 'yes' selection showing (such as in a popup)
		if self.yes_selection:
			self.yes_selection.trigger_action(duration=0.1)
			self.yes_selection = None
			return
		
		## navigate library viewer
		if qUtility.isLibraryShowing(self):
			tree = self.current_popup.tree
			if cmd == "enter":
				if cmd_data == "select_module":
					self.current_popup.addSelectedModule(self.current_popup)
					self.closeSearchBox()
					return
		
			
		## navigate model
		if cmd == "enter":
				
			## toggle a node open/closed by pressing enter
			if cmd_data == "focus_node":
				
				item = self.search_manager.last_selected_search_item
				
				node = None
				for the_node in self.model_edit_tree_obj.iterate_all_nodes():
					if the_node.text == item:
						node = the_node
				
				if not node:
					return
					
				self.model_edit_tree_obj.select_node(node)
				self.selected = node
				self.target_node = self.model_file+"/"+node.path[:-1]
				self.tree_manager.openAllParents(node)
				self.display_manager.updatePropertyWindow()
				self.display_manager.updateDescriptionWindow(node.text)
				
			## toggle a node open/closed by pressing enter
			if cmd_data == "open_node":
				if not self.model_edit_tree_obj.selected_node:
					return
				
				self.model_edit_tree_obj.toggle_node(self.model_edit_tree_obj.selected_node)
				self.tree_manager.openAllParents(self.model_edit_tree_obj.selected_node)
				
			## open a definition library via the 'alt+d' search menu
			if cmd_data == "open_library":
				self.target_node = self.selected.path
				self.open_popup("load_module")
				self.closeSearchBox()
				
				
	@mainthread		
	def navigateWithArrows(self, cmd):
		
		self.closeTooltip()
		
		## navigate search box
		if self.search_box:			
			self.search_manager.navigateWithArrows(cmd)
			return
			
		## navigate library viewer
		if qUtility.isLibraryShowing(self):	
			tree = self.current_popup.tree
			index = self.tree_manager.getSelectedTreeIndex(tree)
			
			if not index or index == "empty":
				index = 0
							
			if cmd == "up":
				index = index-1
			if cmd == "down":
				index = index+1
			if index < 0:
				index = 0
			i = 0
			the_node = None
			for node in tree.iterate_open_nodes():
				if not node.parent or node.parent == None:
					continue
				if i == index:
					if node.text in self.valid_modules or node.text == "Library":
						index = index+1
						i = i + 1
						continue
					the_node = node
					break
				i = i + 1
						
			if not the_node:
				return
						
			self.selected = the_node
			
			if not the_node.path.split("/")[-2] == "samples":
				self.target_node = self.model_file+"/"+the_node.path[:-1]
			tree.select_node(the_node)
			the_node.on_touch_down(None)
			
			return	
						
		## navigate the model
		tree = self.model_edit_tree_obj
		index = self.tree_manager.getSelectedTreeIndex(tree)
			
		if not index or index == "empty":
			index = 0
				
		if cmd == "up":
			index = index-1
		if cmd == "down":
			index = index+1
		if index < 0:
			index = 0
		i = 0
		the_node = None
		for node in tree.iterate_open_nodes():
			if not node.parent or node.parent == None:
				continue
			if i == index:
				if node.text == "Model":
					index = index+1
					i = i + 1
					continue
				the_node = node
				break
			i = i + 1
			
		if not the_node:
			return
			
		if not hasattr(the_node, "path"):
			return
			
		tree.select_node(the_node)
		
		self.target_node = self.model_file+"/"+the_node.path[:-1]
		self.selected = the_node
		qEventManager.postEvent(Event("refresh_property_view", "task", "refresh_properties", {}))
		self.full_path = the_node.path+the_node.text
		self.updateModelInformationView(the_node)
		self.displayInfo()
		#self.display_manager.updateDescriptionWindow()
    
	def openNode(self, cmd):
		node = self.getSelectedModelNodeWithLibraryCheck()
		if not node:
			return
		if not node.is_open:
			self.toggleModelTreeNode(node)
		
			
	def closeNode(self, cmd):
		node = self.getSelectedModelNodeWithLibraryCheck()
		if not node:
			return
		if node.is_open:
			self.toggleModelTreeNode(node)
	
	def toggleModelTreeNode(self, node):	
			self.model_edit_tree_obj.toggle_node(node)
			
	def getSelectedModelNodeWithLibraryCheck(self):
		if qUtility.isLibraryShowing(self):
			return None
		return self.model_edit_tree_obj.selected_node
		
		
    #######################################################
    ######			EXAMPLES 						#######  
    #######################################################
    		
	def loadExampleBenchByName(self, bench_name):
		self.loadExampleBenchFile(bench_name, self.example_benches_dir)
		
	def loadExampleBench(self, popup):
		self.loadExampleBenchFile(popup.the_text.text, popup.the_dir.text)
		popup.dismiss()

	def loadExampleBenchFile(self, the_file, the_dir):
		self.workbench_file = the_file
		self.workbench_dir = the_dir
		print "\n\n== [ Easybiotics "+App.get_running_app().getSimbioticsVersion()+" loading example workbench ] ==\n\nProject directory: " + the_dir +"\nProject file: " + the_file+"\n\n"
		self.workbench_manager.loadWorkbenchFromFile(the_file, the_dir)
		self.saveEverythingToUserDir()
		
	def saveEverythingToUserDir(self):
		if qUtility.isLibraryShowing(self):
			print "Can not save model whilst library showing"
			return
			
		self.model_manager.saveModelFileAs(self.model_file, qEasybiotics.default_model_dir)
		self.config_manager.saveConfigFileAs(self.config_file, qEasybiotics.default_config_dir)
		self.graph_manager.saveGraphsFileAs(self.current_graphs_file, qEasybiotics.graphs_dir)
		self.parameter_sweeper.saveParameterSweepFileAs(self.current_parameter_sweep_file, qEasybiotics.parameter_sweep_dir)
		self.workbench_manager.saveWorkbench(self.workbench_file, qEasybiotics.default_workbench_dir, True)
			
	def loadExampleModel(self, example_model_file):
		self.model_file = example_model_file
		self.model_dir = self.examples_dir
		
		print "\n\n== [ Easybiotics "+App.get_running_app().getSimbioticsVersion()+" loading example model ] ==\n\nModel directory: " + self.model_dir +"\nModel file: " + self.model_file+"\n\n"
		
		self.ensureScreen()
		self.closePopup()
		self.generateAndRenderModel(example_model_file, example_model_file, self.examples_dir, qEasybiotics.default_model_dir)
		self.generateAndRenderConfig(qEasybiotics.config_template_file, qEasybiotics.default_config_file, qEasybiotics.templates_dir, qEasybiotics.default_config_dir)	
		self.generateMasterTree()

		self.model_dir = qEasybiotics.default_model_dir
		
		## save the new model
		self.model_manager.saveModel(True)

      
	def setValue(self, instance, value):
		instance.text = value
		
		dir = instance.popup.getDir()
		
		if instance.mode == "file":
			self.popup_manager.colourIfFileExists(instance, dir+value)
			
		elif instance.mode == "dir":
			self.popup_manager.colourIfDirExists(instance, value)
		    
	def setWorkbenchFile(self, instance, value):
		self.workbench_file = str(value).split("/")[-1]
		dir = "/".join(str(value).split("/")[:-1])+"/"
		if not dir == "/":
			self.workbench_dir = dir
		instance.text = value
		self.popup_manager.colourIfFileExists(instance, value, True)
    
	def setModelFile(self, instance, value):
		self.model_file = str(value).split("/")[-1]
		dir = "/".join(str(value).split("/")[:-1])+"/"
		if not dir == "/":
			self.model_dir = dir
		instance.text = value
		self.popup_manager.colourIfFileExists(instance, value, True)
    
	def setConfigFile(self, instance, value):
		self.config_file = str(value).split("/")[-1]
		dir = "/".join(str(value).split("/")[:-1])+"/"
		if not dir == "/":
			self.workbench_dir = dir
		self.config_dir = "/".join(str(value).split("/")[:-1])+"/"
		instance.text = value
		self.popup_manager.colourIfFileExists(instance, value, True)
    
	def setGraphsFile(self, instance, value):
		self.current_graphs_file = str(value).split("/")[-1]
		dir = "/".join(str(value).split("/")[:-1])+"/"
		if not dir == "/":
			self.current_graphs_dir = dir
		self.graph_manager.current_graphs_file = self.current_graphs_dir+self.current_graphs_file
		instance.text = value
		self.popup_manager.colourIfFileExists(instance, value, True)
    
	def setParameterSweepFile(self, instance, value):
		self.current_parameter_sweep_file = str(value).split("/")[-1]
		dir = "/".join(str(value).split("/")[:-1])+"/"
		if not dir == "/":
			self.current_parameter_sweep_dir = dir
		self.parameter_sweeper.current_parameter_file = self.current_parameter_sweep_dir+self.current_parameter_sweep_file
		instance.text = value
		print self.parameter_sweeper.current_parameter_file
		self.popup_manager.colourIfFileExists(instance, value, True)
	
	def exportModule(self):
		selected = self.model_edit_tree_obj.selected_node
		if not selected:
			return
		self.module_manager.exportModule(selected)
	

		
    #######################################################
    ######			SAVING 							#######  
    #######################################################
    
	def saveAllChangesAs(self):
		self.open_popup("save_all_changes_as")
		
	def saveAllChanges(self):
		if qUtility.isLibraryShowing(self):
			print "Can not save model whilst library showing"
			return
			
		if not self.master_tree:
			data = {}
			#qEventManager.postEvent(Event("no_tree", "notification", "no_run", data))
			self.last_action = "No workbench items to save"
			self.displayInfo()
			return
			
		if self.save_targets.get("bench"):
			self.save_functions.get("bench")(self.save_targets.get("check_overwrite"))
			self.last_action = "Saved all changes" 
			self.displayInfo()
			self.display_manager.taken_time = False
			return
			
		for target, save in self.save_targets.iteritems():
			if save:
				func = self.save_functions.get(target)
				if func:
					result = func(self.save_targets.get("check_overwrite")) 
		self.last_action = "Saved all changes" 
		self.displayInfo()
							
	def saveModelAndConfig(self):
		self.model_manager.saveModel()
		self.config_manager.saveConfig()
          
	def saveCurrentModel(self, check_overwrite=True):
		self.saveOpenNodes()
		self.model_manager.saveModelCurrentState(not check_overwrite)
		#self.loadOpenNodes()
		
	def saveCurrentConfig(self, check_overwrite=True):
		self.config_manager.saveConfig(not check_overwrite)
		
	def saveCurrentWorkbench(self, check_overwrite=True):
		self.workbench_manager.saveCurrentWorkbench(not check_overwrite)
		
	def saveCurrentGraphs(self, check_overwrite=True):
		workbench = self.workbench_file
		if workbench.replace(".json","").isspace():
			workbench = None
		self.graph_manager.saveCurrentGraphs(workbench, not check_overwrite)
    
    
	def saveCurrentSweeps(self, check_overwrite=True):
		workbench = self.workbench_file
		if workbench.replace(".json","").isspace():
			workbench = None
		self.parameter_sweeper.saveCurrentParameterSweep(workbench, not check_overwrite)


	def saveOpenNodes(self, close_popup=True):
		self.open_nodes = []
		if self.current_popup:
			if close_popup:
				self.current_popup.dismiss() 
			else:
				selected = self.selected ## store which node was selected

		app = App.get_running_app()
		the_model_tree = app.root.get_screen("model_edit").ids.model_tree
		for node in the_model_tree.iterate_all_nodes():
			if node.is_open:
				self.open_nodes.append(node.text)
		
    ###############################################################################################
    ################      Load Trees 						    ###############
    ###############################################################################################
    
	def populate_library(self, root):
		self.library_tree = json.loads(subprocess.check_output(["tree -J "+ root], shell=True))

	def loadLibraryTree(self):
		
		with open(simbiotics_library_file) as data_file:
			library_tree = json.load(data_file)
		self.closePopup()
		print "Reloaded the library tree from ["+simbiotics_library_file+"]"
        
	

    ###############################################################################################
    ################      Interact 						    ###############
    ###############################################################################################

	def touch(self, *args, **kwargs):
		tree_view_label, motion = args
		if tree_view_label.is_selected and self.selected != tree_view_label:
			self.selected = tree_view_label

	def touchModel(self, *args, **kwargs):
		tree_view_label, motion = args
		if tree_view_label.is_selected and self.selected != tree_view_label:
			self.selected = tree_view_label
			self.full_path = tree_view_label.path+tree_view_label.text
			self.updateModelInformationView(tree_view_label)
		self.displayInfo()

	def updateModelInformationView(self, tree_view_label):
		app = App.get_running_app()
		the_entry = self.tree_manager.getEntry(self.selected.path+self.selected.text)
		if not the_entry:
			return
		app.root.get_screen("model_edit").ids.model_display_id.text = str(the_entry["id"])
		app.root.get_screen("model_edit").ids.model_display_data.text = str(the_entry["data"])
		app.root.get_screen("model_edit").ids.model_display_data.scroll_x = 0
		self.display_manager.updateDescriptionWindow(self.selected.text)
         
	def click(self):
		self.remove_bubble()


    ###############################################################################################
    ################      Run/Save/Load/Refresh Model				    ###############
    ###############################################################################################
  
	def stopSimulations(self, stop_all=False):
		simbiotics.stopSimulations(stop_all)
		qEventManager.postEvent(Event("stopped_simulations", "notification", "stop", {"life_span":1}))
		
	def runAndAnalyseMultiGraph(self, popup, info=None, store_files=True):
		if qUtility.isLibraryShowing(self):
			print "Can not run simulation whilst library showing"
			return
			
		print "Running Simbiotics with live graphs)"
		
		if len(self.graph_manager.attached_graph_objects) == 0:
			the_popup = AlertPopup()
			the_popup.size_hint = (0.75, 0.2)
			the_popup.title = "Notification"
			the_popup.the_text.text = "There are no graphs attached to the run - do this via 'Run - Run with live graph plotting' (on the file bar)."
			the_popup.open()
			return
			
		plotters = []
		animations = []
		
		live_graphs = True
		
		if info:
			if "live" in info.keys():
				live_graphs = info.get("live")

		p = Process(target=self.runAnimationInThread, args=(plotters, animations, info, live_graphs))
		p.start()
		
		if not info:
			self.runModel(store_files)

	
	def runAnimationInThread(self, plotters, animations, info, live_graphs):
		for graph_id, graph_obj in self.graph_manager.attached_graph_objects.iteritems():
			exporter_id = graph_id
			column_id = graph_obj._x_id
			column_id2 = graph_obj._y_ids
			data_file = graph_obj._file
			
			if not info:
				grapher = LiveGrapher(exporter_id, column_id, column_id2, data_file)
			else:
				all_dirs = info.get("all_dirs")
				if live_graphs:
					grapher = MultiLiveGrapher(exporter_id, column_id, column_id2, all_dirs, data_file)
				else:
					grapher = MultiGrapher(exporter_id, column_id, column_id2, all_dirs, data_file)
					
			plotters.append(grapher)
		
		if live_graphs:
			for i in range(len(plotters)):
				animations.append(animation.FuncAnimation(plotters[i].fig, plotters[i].animate, interval=1000))
				
		else:
			for i in range(len(plotters)):
				plotters[i].plot()
				
		plt.show()
		
	def runAndAnalyse(self, popup):
		if qUtility.isLibraryShowing(self):
			print "Can not run simulation whilst library showing"
			return
		print "Launching Simbiotics with a live graph"
		#exporter_id = popup.the_exporter.text
		exporter_id = popup.exporter_path.text
		column_id = popup.column.text
		column_id2 = popup.column2.text
		data_file = popup.exporter_path.text
		time.sleep(2)
        
		p = Process(target=self.createLiveGrapher, args=(exporter_id, column_id, column_id2, data_file))
		p.start()
        
		self.runModel()
        
	def createLiveGrapher(self, exporter_id, column_id, column_id2, data_file):
		plotter = LiveGrapher(exporter_id, column_id, column_id2, data_file)
		ani = animation.FuncAnimation(plotter.fig, plotter.animate, interval=1000)
		plt.show()
        
        
	def stopAndRun(self, store_files=True, override=False, popup=None, skipqueue=False, parallel=True):
		self.stopSimulations(True)
		self.runModel(store_files, override, popup, skipqueue, parallel)
		
	def runModel(self, store_files=True, override=False, popup=None, skipqueue=False, parallel=True):
		if popup:
			popup.dismiss()
		
		if qUtility.isLibraryShowing(self):
			print "Can not run simulation whilst library showing"
			return
			
		if not self.master_tree:
			data = {}
			#qEventManager.postEvent(Event("no_tree", "notification", "no_run", data))
			self.last_action = "No model loaded - nothing to run"
			self.displayInfo()
			return
			
		if self.error_notifier_on and not override and len(self.errors) > 0:
			app = App.get_running_app()
			the_popup = EmptyGridPopup()
			the_popup.size_hint = (0.75, 0.5)
			the_popup.title = "Errors in the model"
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Label(font_size=app.fontsize("heading_font_size"), text="There are errors in the model, are you sure you want to run it?"))
			
			errors = self.generateErrorList()
			error_list_adapter = ListAdapter(data=errors, cls=ListItemButton, sorted_keys=[])
			error_list_view = ListView(adapter=error_list_adapter)
	  
			the_popup.grid.add_widget(error_list_view)
			
			inner_grid = GridLayout()
			inner_grid.cols = 5
			inner_grid.add_widget(TransparentLabel())
			button = Button(text="Yes", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.runModel(store_files, True, the_popup), background_color=[0.6, 0.58, 0.65, 0.75])
			self.yes_selection = button
			self.current_popup = the_popup
			inner_grid.add_widget(button)
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Button(text="No", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: the_popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
			inner_grid.add_widget(TransparentLabel())
			
			the_popup.grid.add_widget(inner_grid)
			the_popup.grid.add_widget(TransparentLabel())	
			the_popup.open()
			return
		
			
		if not skipqueue and simbiotics.isRunning():
			app = App.get_running_app()
			the_popup = EmptyGridPopup()
			the_popup.size_hint = (0.5, 0.25)
			the_popup.title = "Notification"
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Label(font_size=app.fontsize("heading_font_size"), text="There is already a simulation running, do you want to run now or add to the queue?"))
			
		
			inner_grid = GridLayout()
			inner_grid.cols = 5
			inner_grid.add_widget(TransparentLabel())
			button = Button(text="Run now", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.runModel(store_files, True, the_popup, True), background_color=[0.6, 0.58, 0.65, 0.75])
			self.yes_selection = button
			inner_grid.add_widget(button)
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Button(text="Add to queue", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.runModel(store_files, True, the_popup, True, False), background_color=[0.6, 0.58, 0.65, 0.75]))
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Button(text="Stop and run", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.stopAndRun(store_files, True, the_popup, True, False), background_color=[0.6, 0.58, 0.65, 0.75]))
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Button(text="Cancel", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: the_popup.dismiss(), background_color=[0.6, 0.58, 0.65, 0.75]))
			inner_grid.add_widget(TransparentLabel())
			
			the_popup.grid.add_widget(inner_grid)
			the_popup.grid.add_widget(TransparentLabel())	
			the_popup.open()
			return
				
		self.closePopup()
		app = App.get_running_app()
		screen = app.root.get_screen('model_edit')
		the_model_file = self.model_dir+self.model_file
		the_config_file = self.config_dir+self.config_file
		the_parameter_file = ""
		the_results_directory = self.tree_manager.getEntryDataFrom(self.config_file+"/results_dir", self.master_tree)
	
		
		data = []
		data.append(the_model_file)
		data.append(the_config_file)
		data.append(the_parameter_file)
		data.append(the_results_directory)
		data.append(self.xms)
		data.append(self.xmx)
		qEventManager.postEvent(Event("normal_run", "notification", "run", {"run_type":"normal","life_span":1}))
		simbiotics.runSimbiotics(data, parallel, store_files)
   
	def generateErrorList(self):
		errors = []
		for location, error in self.errors.iteritems():
			error_string = error.get("type").title()
			error_string = "[ " +error_string + " ] in [ " + location + " ]"
			errors.append(error_string)
		return errors
			
    ###############################################################################################
    ################      Tooltips, Popup and Bubbles						    ###############
    ###############################################################################################

     
	def setTooltip(self, tooltip):
		self.closeTooltip()
		self.tooltip = tooltip
	
	def closeTooltip(self):
		if self.display_manager.selected_text_input:
			self.display_manager.selected_text_input.close_tooltip()
		if self.tooltip:
			Window.remove_widget(self.tooltip)
		
	def open_popup(self, the_target, info=None):
		self.popup_manager.open_popup(the_target, info)
	
	def closePopup(self):
		if self.current_popup:
			self.current_popup.dismiss()
		self.current_popup = None
		self.yes_selection = None
		App.get_running_app().root.get_screen("model").closePopup()
		App.get_running_app().root.get_screen("simbiotics").closePopup()
		self.remove_bubble()
        
	def closePopupAndBubble(self, popup):
		if popup:
			popup.dismiss()
		self.current_popup = None
		self.yes_selection = None
		self.remove_bubble()
		
			
	def remove_bubble(self, *l): 
		if hasattr(self, 'bubb'):
			self.remove_widget(self.bubb)
			del self.__dict__["bubb"];
            
	def getAllEntries(self, library_id):
		pass

	def bufferValue(self, instance, value):
		if instance.target == "xms":
			self.xms = int(value)
		elif instance.target == "xmx":
			self.xmx = int(value)

    ###############################################################################################
    ################      Add Modules 						    ###############
    ###############################################################################################
    
	def setLoadingSavedModule(self, definition_type, dependencies, the_template):
		self.buffer_definition_type = definition_type
		self.buffer_dependencies = dependencies
		self.the_template = the_template
		
	def addTheClickedComplexModule(self, module_id, info=None):
		self.addClickedComplexModule(module_id, self.selected.path+self.selected.text, self.selected.parent_node.text, info)

	def addClickedComplexModule(self, module_id, node_path, parent_id, info=None):
		if(module_id == "Custom"):
			self.open_popup("add_custom")
		if(module_id == "Species"):
			self.open_popup("add_species")
		if(module_id == "Solid" or module_id == "Cyclical" or module_id == "No return"):
			self.boundary_id = info.destination
			self.open_popup("add_boundary")




		
	def removeModuleCheck(self):
		if not qUtility.isLibraryModuleOrInnerHub(self):
			return
			
		app = App.get_running_app()
		fontsize = app.fontsize("subheading_font_size")
		the_popup = EmptyGridPopup()
		the_popup.key = "check_remove"
		the_popup.grid.cols = 1
		the_popup.size_hint = (0.7, 0.2)
		the_popup.grid.add_widget(Label(text="Are you sure you want to remove the module?", font_size=fontsize))
		self.current_popup = the_popup
		
		inner_grid = GridLayout()
		inner_grid.cols = 5
		inner_grid.add_widget(TransparentLabel())
		button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.removeModule(the_popup), background_color=[0.6, 0.58, 0.65, 0.75])
		self.yes_selection = button
		inner_grid.add_widget(button)
		inner_grid.add_widget(TransparentLabel())
		inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: self.closePopupAndBubble(the_popup), background_color=[0.6, 0.58, 0.65, 0.75]))
		inner_grid.add_widget(TransparentLabel())
		the_popup.grid.add_widget(inner_grid)
		the_popup.grid.add_widget(TransparentLabel())		
		the_popup.open()
       
		
	def removeModule(self, popup=None):
		self.closePopupAndBubble(popup)
        
		if not qUtility.isLibraryModuleOrInnerHub(self):
			return
		print "Removing module: " + self.selected.path+self.selected.text
		self.last_action = "Deleted module [ "+self.selected.text+" ]"
		self.displayInfo()
		self.tree_manager.removeEntry(self.selected.path, self.selected.text)
		self.remove_bubble()
		self.refreshTree()
		self.display_manager.clearDisplayPanel()
		self.selected = None
        
	def addModuleToByCopy(self, module_id, the_data, display_name):
		print "Trying to copy module ["+str(module_id)+"] as ["+display_name+"] to ["+str(self.target_node)+"]" 
		data = {}
		data['id'] = display_name
		data['data'] = the_data.get('data')
		self.tree_manager.appendEntry(self.target_node, the_data)
		self.module_names[display_name] = module_id
		self.closePopup()
		self.refreshTree()
		self.last_action = "Pasted module [ "+display_name+" ]"
		self.displayInfo()
		self.attachment_info = None
		data = {}
		data["parent_id"] = self.target_node.split("/")[-1]
		data["module_id"] = module_id
		data["module_name"] = display_name
		data["life_span"] = 1
		qEventManager.postEvent(Event("new_module", "notification", "added", data))
	
	def addDependency(self, dependency, dependee_id, depenedee_path):
		
		dependency_id = dependency.get("id")
		dependency_data = dependency.get("data")
		
		dependency_module_id = self.tree_manager.getEntryDataFrom("module_id", dependency)
		dependency_module_data = self.tree_manager.getEntryDataFrom("module_data", dependency)
		dependency_module_name = self.tree_manager.getEntryDataFrom("name", dependency)
		dependency_definition_type = self.tree_manager.getEntryDataFrom("definition_type", dependency)
		dependency_path = self.model_file+"/"+dependency_definition_type
		
		print "dependency_module_id" + str(dependency_module_id)
		print "dependency_module_data" + str(dependency_module_data)
		print "dependency_module_name" + str(dependency_module_name)
		print "dependency_definition_type" + str(dependency_definition_type)
		print "dependency_path" + str(dependency_path)
		dependee_path = self.target_node
		dependee_template = self.current_template
		self.current_template = dependency_module_data
		self.target_node = dependency_path
		
		self.addModuleTo(dependency_module_id, dependency_path, 0, dependency_module_name, None, True)
		self.current_template = dependee_template
		self.target_node = dependee_path
		
	
	def substituteTemplateNames(self, to_substitute):
		qUtility.doSubstitutions(self.current_template, to_substitute)
			
	def addModuleTo(self, module_id, path="", n=0, display_name=None, info=None, ignore=False, load_dependencies=True, checked_dependencies=False, alert=None):
		if alert:
			self.closePopupAndBubble(alert)
			
		if self.target_node[0] == "/":
			self.target_node = self.model_file+self.target_node
		
		if not self.target_node.startswith(self.model_file):
			self.target_node = self.model_file+"/"+self.target_node
			
			
		print "Trying to add module ["+str(module_id)+"] to ["+str(self.target_node)+"] with display name ["+str(display_name)+"] and ignore ["+str(ignore)+"]" 
		
		module_data = self.current_template
			
		if load_dependencies and self.buffer_definition_type and not ignore:
				
			definition_type = self.buffer_definition_type.get('data')
			dependencies = self.buffer_dependencies.get('data')
			
			if not checked_dependencies and len(dependencies) > 0:
				alert = EmptyGridPopup()
				alert.open()
				alert.grid.cols = 1
				alert.size_hint = (0.5, 0.3)
				
				app = App.get_running_app()
				
				label = Label(text="Do you want to load all dependency modules?", font_size=app.fontsize("subheading_font_size"))
				
				inner_grid = GridLayout()
				inner_grid.cols = 5
				
				button1 = CustButton(text="Yes", on_press= lambda a:self.addModuleTo(module_id, path, n, display_name, info, ignore, True, True, alert), font_size=app.fontsize("subheading_font_size"), background_color=[0.45, 0.45, 0.52, 0.7])
				button2 = CustButton(text="No", on_press= lambda a:self.addModuleTo(module_id, path, n, display_name, info, ignore, False, True, alert), font_size=app.fontsize("subheading_font_size"), background_color=[0.45, 0.45, 0.52, 0.7])
				button3 = CustButton(text="Cancel", on_press= lambda a:self.closePopupAndBubble(alert), font_size=app.fontsize("subheading_font_size"), background_color=[0.45, 0.45, 0.52, 0.7])
				
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(button1)
				inner_grid.add_widget(button2)
				inner_grid.add_widget(button3)
				inner_grid.add_widget(TransparentLabel())
				alert.grid.add_widget(label)
				alert.grid.add_widget(inner_grid)
				alert.grid.add_widget(TransparentLabel())
				
				return
				
			for dependency in dependencies:
				self.addDependency(dependency, module_id, path)
				
			path = self.model_file+"/"+definition_type
			self.target_node = path
			self.buffer_definition_type = None
			self.addModuleTo(module_id, path, n, display_name, info)
			return
			
			
		print "Trying to add module ["+str(module_id)+"] to ["+str(self.target_node)+"]" 

		## REMOVE THE DEPEDENCIES FROM THE MODULE DATA (so that the module in the model doesn't contain them)
		to_remove = None
		if module_data:
			for item in module_data:
				if item.get('id') == "dependencies":
					to_remove = item
					break
		if to_remove:
			module_data.remove(to_remove)
				

		the_name = None
        
		if info:
			the_name = info.get("the_name")
			
		boundary_list = []
		boundary_list.append('inactive')
		boundary_list.append('cyclical')
		boundary_list.append('solid')
			
		
		if display_name == None:
			display_name = module_id
			
		display_name = display_name.replace(" ", "")
		display_name = display_name.replace("\n", "")
			
		if self.tree_manager.alreadyExists(display_name, path, self.target_node):
			old_name = display_name
			
			split_display_name = display_name.split("_")
			if self.isANumber(split_display_name[-1]):
				display_name = "_".join(split_display_name[:-1])
			display_name = display_name+"_"+str(n)
			n += 1
			
			to_substitute = {old_name : display_name}
			self.substituteTemplateNames(to_substitute)
			self.addModuleTo(module_id, path, n, display_name, info, True) 
			return
           
		print "Creating [module_id="+module_id+", display_name="+display_name+"]"
		data = {}
		data['id'] = display_name
		data['data'] = self.createDataFor(module_id, display_name, self.target_node, path)  

		self.current_template = None
		self.tree_manager.appendEntry(self.target_node, data)
		self.closePopup()
		self.refreshTree()
        
		if the_name:
			self.module_names[display_name] = the_name
		
		if info:
			the_property = info.get("the_property")
			the_property_path = info.get("the_property_path")
			self.tree_manager.updateEntryIn(the_property_path, display_name, self.master_tree.get("data"))
			if info.get("focussed_text_input"):
				info.get("focussed_text_input").text = display_name
			if info.get("spinner"):
				info.get("spinner").values.append(display_name)
			self.selected = info.get("selected")
			#self.display_manager.updatePropertyWindow()
		self.last_action = "Added module [ "+display_name+" ]"
		self.displayInfo()
		self.attachment_info = None
        
		event_data = {}
		event_data["parent_id"] = self.target_node.split("/")[-1]
		event_data["module_id"] = module_id
		event_data["module_name"] = display_name
		event_data["life_span"] = 1
		qEventManager.postEvent(Event("new_module", "notification", "added", event_data))
		self.tree_manager.selectNodeByNameAndPath(display_name, self.target_node, self.model_edit_tree_obj)

	def createDataFor(self, module_id, display_name, the_type, path="", check_type=False):
		#the_data = []
        
		#full_path = str(path)+str(module_id)
         
		#if not check_type:
		#	if the_type == self.model_file+"/behaviours":
		#		return self.createDataFor(module_id, display_name, the_type, path, True)

		return self.current_template
        
	def resolveModuleData(self, full_path):
		module_entry = self.tree_manager.getEntryFrom(full_path, self.library_tree)
		return self.tree_manager.getEntryFrom("template", module_entry);

	def select_module(self, selection):
		path = str(selection)
		tokens = path.split("/")
		the_path = ""
		for x in range(len(tokens)):
			if x == 0:
				continue
			the_path = the_path + "/" +tokens[x]
		the_module_id = the_path.split("/")
		the_module_id = the_module_id[len(the_module_id)-1]
		the_module_id = the_module_id.replace(".java']", "")
		self.addTheClickedModule("Module", the_module_id)
		self.closePopup()
    
	def addBindingSite(self):
		the_popup = self.current_popup
		if not the_popup:
			print "Error! Could not add the binding site"
			return
		
		path = self.ids.model_tree.selected_node.path
	
		print "Creating [site_id="+the_popup.site_id.text+", node="+self.target_node+", path="+path+"]"
		
		species_data = {}
		species_data['id'] = "site_id"
		species_data['data'] = the_popup.site_id.text
		
		inherited_data = {}
		inherited_data['id'] = "inherited"
		inherited_data['data'] = the_popup.inherited.active
		
		all_data = []
		all_data.append(species_data)
		all_data.append(inherited_data)

		self.addModuleToGeneral("BindingSite", all_data, self.selected.path)
		 
	def addMembraneFlux(self):
		the_popup = self.current_popup
		if not the_popup:
			print "Error! Could not add the membrane flux"
			return
			
		selected_id = the_popup.spinner.text
		path = self.ids.model_tree.selected_node.path
	
		print "Creating [flux_id="+selected_id+", node="+self.target_node+", path="+path+"]"
		
		
		species_data = {}
		species_data['id'] = "chemical_id"
		species_data['data'] = selected_id
		
		rate_data = {}
		rate_data['id'] = "permeation_coefficient"
		rate_data['data'] = the_popup.rate.text
		
		osmotic = {}
		osmotic['id'] = "osmotic"
		osmotic['data'] = the_popup.osmotic.active
		
		poisson = {}
		poisson['id'] = "poisson"
		poisson['data'] = the_popup.poisson.active
		
		interpolated = {}
		interpolated['id'] = "interpolated"
		interpolated['data'] = the_popup.interpolated.active
		
		all_data = []
		all_data.append(species_data)
		all_data.append(rate_data)
		all_data.append(osmotic)
		all_data.append(poisson)
		all_data.append(interpolated)

		self.addModuleToGeneral("MembraneFlux", all_data, self.selected.path)
		   		
	def addFlux(self):
		the_popup = self.current_popup
		if not the_popup:
			print "Error! Could not add the flux"
			return
		selected_id = the_popup.spinner.text
		path = self.ids.model_tree.selected_node.path
	
		print "Creating [flux_id="+selected_id+", node="+self.target_node+", path="+path+"]"
		
		
		species_data = {}
		species_data['id'] = the_popup.id_target
		species_data['data'] = selected_id
		
		rate_data = {}
		rate_data['id'] = "rate"
		rate_data['data'] = the_popup.rate.text
		
		all_data = []
		all_data.append(species_data)
		all_data.append(rate_data)

		flux_name = ""
		if the_popup.id_target == "species_id":
			flux_name = "BacterialFlux"
		else:
			flux_name = "ChemicalFlux"
			
		self.addModuleToGeneral(flux_name, all_data, self.selected.path)

	def attachDefinition(self, the_popup, the_key):
		
		selected_id = the_popup.spinner.text
		
		if selected_id == "...":
			return
			
		path = self.ids.model_tree.selected_node.path
	
		print "Creating [flux_id="+selected_id+", node="+self.target_node+", path="+path+"]"
		self.addModuleToGeneral(selected_id, [], self.selected.path)
		
	def addEnvironmentInterface(self):
		the_popup = self.current_popup
		path = self.ids.model_tree.selected_node.path
	
		print "Creating [interface_id="+the_popup.axis.text+", node="+self.target_node+", path="+path+"]"

		axis_data = {}
		axis_data['id'] = "axis"
		axis_data['data'] = the_popup.axis.text
		
		axis_face_data = {}
		axis_face_data['id'] = "axis_face"
		axis_face_data['data'] = the_popup.axis_face.text

		all_data = []
		all_data.append(axis_data)
		all_data.append(axis_face_data)

		self.addModuleToGeneral("EnvironmentInterface", all_data, self.selected.path)
		
	def addModuleToGeneral(self, module_id, the_data, path="", n=0, display_name=None):
		print "Trying to add ["+str(module_id)+"] to ["+str(self.target_node)+"]" 
        
		if display_name == None:
			display_name = module_id
			
		if self.tree_manager.alreadyExists(display_name, path, self.target_node):
			display_name = module_id+"_"+str(n)
			n += 1
			self.addModuleToGeneral(module_id, the_data, path, n, display_name) 
			return
           
		print "Creating [module_id="+module_id+", display_name="+display_name+", node="+self.target_node+", path="+path+"]"
		data = {}
		data['id'] = display_name
		data['data'] = the_data
		self.tree_manager.appendEntry(self.target_node, data)
		self.current_template = None
		self.closePopup()
		self.refreshTree()
    
    
		
	def isPrimitive(self, value):
		return isinstance(value, int) or isinstance(value, float) or isinstance(value, basestring) or isinstance(value, bool)
	
	def resolveModuleTypeName(self, full_path, module_id):
		data = self.tree_manager.getEntryDataFrom(full_path+module_id, self.master_tree)
		
		if self.isPrimitive(data):
			return data
			
		if not data:
			return module_id
			
		for entry in data:
			if self.isPrimitive(entry):
				return entry
				
			if "_type" in entry.get("id").encode("utf-8"):
				return entry.get("data")

		return module_id
			
	def useModuleIdClippedAsName(self, full_path, module_id):	
		data = self.tree_manager.getEntryDataFrom(full_path+module_id, self.master_tree)
		if self.isPrimitive(data):
			return data
			
		if not data:
			return
			
		for entry in data:
			if self.isPrimitive(entry):
				return entry
				
			if "_id" in entry.get("id").encode("utf-8"):
				return entry.get("id").replace("_id", "")	
		return None
			
 
		
	def getType(self, module_id):
		type = self.tree_manager.getEntryDataFrom(module_id, self.types_tree)

		if type == "String":
			type = "text"
		elif type == "double" or type == "Double":
			type = "decimal"
		elif type == "int" or type == "Integer":
			type = "integer"	
		elif type == "String[]":
			type = "array_text"	
		elif type == "double[]" or type == "Double[]":
			type = "array_demicals"	
		elif type == "int[]" or type == "Integer[]":
			type = "array_integers"	
		return type
		

    
	def addModuleShortcut(self, module_id, parent_id, property_path, items=None):
		info = {}
		info["the_property"] = module_id
		info["the_property_path"] = property_path
		info["the_key"] = parent_id
		info["the_path"] = self.model_file
		info["the_parent"] = parent_id
		info["selected"] = self.selected
		
		if items:
			focussed_text_input = items.get("focussed_text_input")
			if focussed_text_input:
				info["focussed_text_input"] = focussed_text_input
			spinner = items.get("spinner")
			if spinner:
				info["spinner"] = spinner	
		
		self.attachment_info = info
		self.open_popup("load_module", info)
		
	def spinnerSelection(self, instance, value):
		if value == "...":
			return
		instance.target.text = value
		instance.text = "..."
		
	def spinnerSelectionConcat(self, instance, value):
		if value == "...":
			return
		if len(instance.target.text) != 0:
			instance.target.text += " AND "
		instance.target.text += value
		instance.text = "..."
			
	def getBindingNodeParent(self, module_id):
		return self.parents.get(module_id)
				
	def getAllPotentialBindings(self, property_id, module_id=None):
		parent_id = self.getBindingNodeParent(property_id)
	
		## IF GETTING BINDING SITES 
		if parent_id == "sites":
			return self.getAllPotentialBindings_BindingSites()
			
		if not property_id.endswith("_id"):
			domain_prefix = self.id_map.get(parent_id)
			if domain_prefix:
				property_id = domain_prefix + "_id"
				
		values = []
		data = self.tree_manager.getEntryDataFrom(parent_id, self.model_tree)
		
		if not data:
			return []
		
		for obj in data:
			properties = obj.get("data")
			for prop in properties:
				print "prop.getid: " + str(prop.get("id"))
				if property_id == prop.get("id"):
					a_binding = prop.get("data")
					if module_id:
						
						if not a_binding == module_id:
							values.append(a_binding)
					else:
						values.append(a_binding)	
		return values
		
	def getAllPotentialBindings_BindingSites(self):
		values = []
		tmp = self.tree_manager.getEntryDataFrom("behaviours", self.model_tree)
		for module in tmp:
			module_data = module.get("data")
			for data_obj in module_data:
				if data_obj.get("id") == "sites":
					for a_site in data_obj.get("data"):
						for a_site_data in a_site.get("data"):
							if a_site_data.get("id") == "site_id":
								values.append(a_site_data.get("data"))
								tmp = self.tree_manager.getEntryDataFrom("behaviours", self.model_tree)
		tmp = self.tree_manager.getEntryDataFrom("surface_properties", self.model_tree)
		for module in tmp:
			module_data = module.get("data")
			for data_obj in module_data:
				if data_obj.get("id") == "surface_structures":
					sites = data_obj.get("data")
					the_sites = sites.split(" AND ")
					for a_site in the_sites:
						values.append(a_site.replace(" ", ""))
						
		return values
		
	@mainthread		
	def addNewModuleProperty(self, module_id, data, full_path, grid):
		print "Adding new [module_id="+str(module_id)+", data="+str(data)+", full_path="+str(full_path)+"]"
		if module_id == "samples":
			self.open_popup("add_sample", full_path)
			return
			
		popup = EmptyGridPopup("add_inner_definition")
		popup_grid = popup.grid
		popup_grid.cols = 2
		#popup.bind(on_dismiss=self.closePopup())
		
		
## 1    ###### for now popup doesn't open
		#popup.open()
		#self.current_popup = popup
		
		app = App.get_running_app()
		popup_grid.add_widget(Label(text="Add a new instance to "+module_id, font_size=app.fontsize("label_font_size")))
		popup_grid.add_widget(TransparentLabel())
		the_template = self.resolveModuleData("structures/"+module_id)
		if not the_template:
			print "AddNewModuleProperty error ! Can not locate the template for ["+module_id+"]"
			return
		
		data = the_template.get('data')
		template_data = copy.deepcopy(data)
		
		# wrap the new template data in the structure which is to be added
		new_template_data = {}
		
		# IF WE'RE MODIFIYING A NEW MODULE TEMPLATE
		if self.current_popup:
			if hasattr(self.current_popup, "popup_id"):
				if self.current_popup.popup_id == "add_module_popup":
					self.current_inner_template = template_data
					new_template_data['id'] = self.resolvePropertyName(module_id, self.current_template)
					new_template_data['data'] = template_data
					self.display_manager.populatePropertyWindow(popup_grid, module_id, template_data, full_path, False)
					full_path = full_path.replace(self.model_file+"/", "")
					popup_grid.add_widget(Button(text="Add", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: self.addToCurrentInnerTemplate(module_id, new_template_data, popup, grid, full_path), background_color=[0.45, 0.45, 0.52, 0.7]))
					return
					
		# IF WE'RE MODIFYING AN EXISTING TREE NODE
		self.current_template = template_data
		new_template_data['id'] = self.resolvePropertyName(module_id, self.model_tree, full_path)
		new_template_data['data'] = template_data
		
		self.display_manager.populatePropertyWindow(popup_grid, module_id, template_data, full_path, False)

		
		full_path = full_path.replace(self.model_file+"/", "")
		
## 2    ######################## do this for now then return (instead of creating submodules as template, just add them an do modification in property viewer)	
		self.addToCurrentTemplate(module_id, new_template_data, popup, grid, full_path)
		return
		
		popup_grid.add_widget(TransparentLabel())
		popup_grid.add_widget(TransparentLabel())
		popup_grid.add_widget(Button(text="Add", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: self.addToCurrentTemplate(module_id, new_template_data, popup, grid, full_path), background_color=[0.55, 0.55, 0.62, 0.75]))
		popup_grid.add_widget(Button(text="Cancel", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: popup.dismiss(), background_color=[0.55, 0.55, 0.62, 0.75]))
		popup_grid.add_widget(TransparentLabel())
		popup_grid.add_widget(TransparentLabel())
		
		a_label = DisplayLabel(text="To create an equation, select one of the species you've defined in the properties, and write the right-hand side of the equation expressing its dynamics, then press the 'Add' button above.", font_size=app.fontsize("label_font_size"))
		a_label.color = [0.7, 0.7, 1.0, 1.0]
		popup_grid.add_widget(a_label)
		popup_grid.add_widget(TransparentLabel())
		popup_grid.add_widget(TransparentLabel())
		popup_grid.add_widget(TransparentLabel())
		
		
	
	def resolvePropertyName(self, module_id, the_template, full_path=None):
		name = self.structures.get(module_id)
		if not name:
			name = ""

		if not full_path:
			sub_path = ""	
			template = {}
			template['id'] = "template"
			template['data'] = the_template
		
		else:
			template = self.model_tree
			sub_path = ""
			path_tokens = full_path.split("/")
			for i in range(len(path_tokens)-1):
				sub_path += path_tokens[i] +"/"
	
		n = 0
		while self.tree_manager.alreadyExistsInPath(name, sub_path, module_id, template):
			stripped_name = ""
			if "_" in name:
				name_tokens = name.split("_")
				if len(name_tokens) > 1:
					for i in range(len(name_tokens)):
						if name_tokens[i].isdigit():
							break
						stripped_name += name_tokens[i] +"_"
				else:
					stripped_name = name_tokens[0]+"_"
				name = stripped_name
			if not name.endswith("_"):
				name = name+"_"
			name = name+str(n)
			n += 1
		
		return name	
			
	def removeNewModuleProperty(self, module_id, data, full_path, grid):
		print "Removing new [module_id="+str(module_id)+", data="+str(data)+", full_path="+str(full_path)+"]"
	
	def addToCurrentTemplate(self, module_id, new_template_data, popup, grid, full_path):	
		print "ADDING TO TEMPLATE: " + str(module_id) + "\tpath: " + str(full_path) + "\tdata: " + str(new_template_data)
		
		self.tree_manager.appendEntryIn(full_path, new_template_data, self.model_tree['data'])
		if popup:
			popup.dismiss()
		self.closePopup()
		self.display_manager.updatePropertyWindow()
		self.refreshTree()
			
	def addToCurrentInnerTemplate(self, module_id, new_template_data, popup, grid, full_path):
		if self.current_popup:
			if hasattr(self.current_popup, "popup_id"):
				if self.current_popup.popup_id == "add_module_popup":
					module_template = self.current_template
					self.tree_manager.appendEntryIn(module_id, new_template_data, module_template)
					self.display_manager.populatePropertyWindow(grid, module_id, module_template, full_path, True)
					self.current_inner_template = None
		self.closePopup()
	
	def isIDforModule(self, full_path):
		tokens = full_path.split("/")
		property_id = tokens[len(tokens)-1]
		module_id = tokens[len(tokens)-3]
		return self.parents.get(property_id) == module_id
					
    
	def isANumber(self, value):
		result = str(value).replace('.','',1).isdigit()
		if not result:
			result = str(value).replace('.','',1).replace('e','',1).replace('+','',1).replace('-','',1).isdigit()
		return result
    
	def isAnInteger(self, value):
		try: 
			int(value)
			return True
		except ValueError:
			return False	
		

								
	def editPropertyChecked(self, instance, value):
		
		type = instance.the_type
		self.editProperty(instance, value)
		
		if str(type) == "decimal":
			self.display_manager.colourNumericalTextInput(instance, value)		
		if str(type) == "integer":
			self.display_manager.colourNumericalIntegerTextInput(instance, value)	
		elif str(type) == "text":
			self.display_manager.colourTextInputsWithBindings(instance, value)
		elif type == [] or str(type) == "[]":
			self.display_manager.colourNumericalTextInput(instance, value)
		elif "array_" in instance.the_type:
			self.display_manager.colourArrayTextInput(instance, value)
			
		if qUtility.isLibraryShowing(self):
			return
			
		## if there's an error report it
		if instance.background_color == [1.0, 0.3, 0.3, 0.8]:
			data = {}
			data["location"] = str(instance.target)
			qEventManager.postEvent(Event("textinput_type_error", "task", "type_error", data))
		
		## if there's not an error, clean up error if there was one
		else:
			if str(instance.target) in self.errors.keys():
				del self.errors[instance.target]
	

	def editPropertyTouch(self, instance, touch):
		print instance
		print touch
		
	def editProperty(self, instance, value):
		if self.current_popup:
			if hasattr(self.current_popup, "popup_id"):
				if self.current_popup.popup_id == "add_module_popup" or self.current_popup.popup_id == "add_inner_definition":
					self.editTemplate(instance, value)
					return
			
		app = App.get_running_app()
		screen = app.root.get_screen('model_edit')
		variable = screen.full_path
		if screen.ids.model_display_id.text == instance.target.split("/")[len(instance.target.split("/"))-1]:
			screen.ids.model_display_data.text = str(value)
		if "_id" in instance.target and self.isIDforModule(instance.target):
			toks = instance.target.split("/")
			target = ""
			for i in range(len(toks)-1):
				target += toks[i]+"/"
			target = target[:-1]
			self.tree_manager.updateEntryID(target, value)
			
			previous_target = instance.target
			new_target = previous_target.replace("/"+str(toks[len(toks)-2])+"/", "/"+str(value)+"/")
			instance.target = new_target
			self.tree_manager.updateEntry(instance.target, value)
		else:
			self.tree_manager.updateEntry(instance.target, value)
	
	def applyVisualisationChanges(self, popup):
		if popup:
			popup.dismiss()
		self.saveCurrentConfig(False)
		
	def addError(self, error_type, error_location):
		error = {}
		error["type"] = error_type
		error["location"] = error_location
		self.errors[error_location] = error
			
	def editTemplate(self, instance, value):
		the_key = instance.target.split("/")[len(instance.target.split("/"))-1]
		
		if hasattr(self, "current_inner_template"):
			if self.current_inner_template:
				self.tree_manager.updateEntryIn(the_key, value, self.current_inner_template)
				return
			
		if not hasattr(self, "current_template"):
			print "EditTemplate error ! No current template detected"
			self.closePopup()
			return
		
		if "_id" in the_key and self.isIDforModule(instance.target):
			toks = instance.target.split("/")
			target = ""
			for i in range(len(toks)-1):
				target += toks[i]+"/"
			target = target[:-1]
			self.tree_manager.updateEntryID(target, value)
			
			previous_target = instance.target
			
			new_target = previous_target.replace("/"+str(toks[len(toks)-2])+"/", "/"+str(value)+"/")

			instance.target = new_target
			self.tree_manager.updateEntryIn(the_key, value, self.current_template)
			
		else:
			self.tree_manager.updateEntryIn(the_key, value, self.current_template)
		
	
