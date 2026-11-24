import matplotlib.pyplot as plt
import matplotlib.animation as animation
import subprocess
import os
import time
import pandas as pd
from matplotlib import style
from collections import OrderedDict
from kivy.uix.image import Image
from kivy.app import App
from kivy.base import runTouchApp
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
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

from qWidgets import *
from qGrapher import *
from qTreeWidgets import *
from qOtherscreens import *
from qTutorial import *
from qColourManager import *
from qDescriptionManager import *
from qImageManager import *
from qSimulator import Simbiotics

from ast import literal_eval
import subprocess
import time
import random
import os
import json
import glob
import copy

global simbiotics
global simbiotics_root
global simbiotics_library_file

import qEasybiotics

simbiotics_library_file = qEasybiotics.simbiotics_library_file

class WorkbenchObject(object):
	
	_workbench_id = ""
	_workbench_type = ""
	_file_dir = ""
	_file_name = ""
	_model = ""
	_config = ""
	_graphs = ""
	_parameter_sweeps = ""
	_attached_graphs = ""
	_attached_sweeps = ""
		
	def __init__(self, _workbench_id, _workbench_type, _file_dir, _file_name, _model, _config, _graphs, _parameter_sweeps, _attached_graphs, _attached_sweeps):
		self._workbench_id = _workbench_id
		self._workbench_type = _workbench_type
		self._file_dir = _file_dir
		self._file_name = _file_name
		self._model = _model
		self._config = _config
		self._graphs = _graphs
		self._parameter_sweeps = _parameter_sweeps
		self._attached_graphs = _attached_graphs
		self._attached_sweeps = _attached_sweeps
		
	def getFile(self):
		if self._file_name.endswith(".json"):
			return self._file_dir+self._file_name
		return self._file_dir+self._file_name+".json"	
			
class qWorkbenchManager(object):
	    
    attached_bench_objects = {}
    the_bench_objects = {}
    bench_objects = []
    current_bench = None
    
    def __init__(self, model_editor):
		self.model_editor = model_editor
		self.loadData()

		
    def loadData(self):
		id = "new_project"
		type = "project"
		model = self.model_editor.model_dir+self.model_editor.model_file
		config = self.model_editor.config_dir+self.model_editor.config_file
		graphs = self.model_editor.graph_manager.current_graphs_file
		parameter_sweeps = self.model_editor.parameter_sweeper.current_parameter_file
		file_dir = self.model_editor.workbench_dir
		file_name = "my_project.json"
    
		attached_graphs = self.model_editor.graph_manager.getAttachedGraphsString()
		attached_parameter_sweeps = self.model_editor.parameter_sweeper.getAttachedSweepsString()
		self.current_bench = WorkbenchObject(id, type, file_dir, file_name, model, config, graphs, parameter_sweeps, attached_graphs, attached_parameter_sweeps)
		self.the_bench_objects[id] = self.current_bench

    def newWorkbench(self, popup):
		file_name = popup.the_text2.text
		file_dir = popup.the_text.text
		
		popup.dismiss()
		
		self.createNewWorkbench(file_name, file_dir)

    def createNewWorkbench(self, file_name, file_dir, overwrite=False, popup=None):
		
		if popup:
			popup.dismiss()
		
		if not file_name.endswith(".json"):
			file_name = file_name + ".json"
			     
		the_file = file_dir + file_name
		
		if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Project file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
					
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.createNewWorkbench(file_name, file_dir, True, popup), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid.add_widget(button)
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
					
		self.model_editor.workbench_file = file_name
		self.model_editor.workbench_dir = file_dir
		
		self.model_editor.resetBench()
		self.model_editor.refresh()
		
		id = file_name.replace(".json","")
		type = "project"
		model = self.model_editor.model_dir+self.model_editor.model_file
		config = self.model_editor.config_dir+self.model_editor.config_file
		graphs = self.model_editor.graph_manager.current_graphs_file
		parameter_sweeps = self.model_editor.parameter_sweeper.current_parameter_file
    
		attached_graphs = self.model_editor.graph_manager.getAttachedGraphsString()
		attached_parameter_sweeps = self.model_editor.parameter_sweeper.getAttachedSweepsString()
		self.current_bench = WorkbenchObject(id, type, file_dir, file_name, model, config, graphs, parameter_sweeps, attached_graphs, attached_parameter_sweeps)
		self.the_bench_objects[id] = self.current_bench
		print "Creating new project ["+file_name+"]"
		if popup:
			popup.dismiss()
	
    def getCurrentBenchID(self):
		return self.current_bench._file_name
		
	########################################################################
	########################################################################
	########################################################################
	########################################################################
	
    def loadWorkbenchFile(self, popup):
		file_name = popup.the_text.text
		file_path = popup.the_text2.text
		self.loadWorkbenchFromFile(file_name, file_path)
		popup.dismiss()
		
		
    def loadWorkbenchFromFile(self, file_name, file_path):
		screen = self.model_editor
		
		if file_name.startswith("/") or file_name.startswith("."):
			the_file = file_name
		else:
			the_file = file_path + file_name
			screen.current_graph_dir = file_path
			
		if not the_file.endswith(".json"):
			the_file = the_file+".json"
			
		print "Loading workbench file ["+the_file+"]"

		screen.workbench_file = file_name
		screen.workbench_dir = file_path
		
		if self.isExampleBench(file_name, file_path):
			"/".join(the_file.split("/")[:-1])+"/"+qEasybiotics.default_workbench_dir
			screen.workbench_dir = qEasybiotics.default_workbench_dir
			
		load_structure = {}
		try:
			with open(the_file) as data_file:
				load_structure = json.load(data_file)
		except Exception, e:
			print "Error! Could not load the bench json data file["+str(the_file)+"] - It either doesn't exist or is malformed."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the bench json data file["+str(the_file)+"] - It either doesn't exist or is malformed."
			alert.open()
			print e
			return
			
		workbench_objs = load_structure.get('data')
		if(workbench_objs == None):
			print "Error! Could not load the bench json data file["+str(the_file)+"] - It either doesn't exist or is malformed."
			return
			
		self.the_bench_objects = {}
		try:
			for obj in workbench_objs:
				_workbench_id = obj.get("_workbench_id")
				_workbench_type = obj.get("_workbench_type")
				_file_dir = obj.get("_file_dir")
				_file_name = obj.get("_file_name")
				_model = obj.get("_model")
				_config = obj.get("_config")
				_graphs = obj.get("_graphs")
				_parameter_sweeps = obj.get("_parameter_sweeps")
				_attached_graphs = obj.get("_attached_graphs")
				_attached_sweeps = obj.get("_attached_sweeps")
				new_obj = WorkbenchObject(_workbench_id, _workbench_type, _file_dir, _file_name, _model, _config, _graphs, _parameter_sweeps, _attached_graphs, _attached_sweeps)
				self.the_bench_objects[_workbench_id] = new_obj
				self.current_bench = new_obj
		except Exception, e:
			print "Error! Could not load the workbench json data file["+str(the_file)+"] - The file is malformed (its contents do not describe workbench objects)."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the workbench json data file["+str(the_file)+"] - The file is malformed (its contents do not describe workbench objects)."
			alert.open()
			print e
			return
			
		if len(self.the_bench_objects) == 0:
			print "Error! No bench objects detected in the workbench file - The file may be malformed (its contents do not describe workbench objects)."
			alert = AlertPopup()
			alert.the_text.text = "No bench objects detected in the workbench file - The file may be malformed (its contents do not describe workbench objects)."
			alert.open()
		else:	
			self.loadWorkbench(self.the_bench_objects[self.current_bench._workbench_id])
		
    def loadWorkbench(self, workbench_obj):
		self.current_bench = workbench_obj
		id = workbench_obj._workbench_id
		model = workbench_obj._model
		file_dir = workbench_obj._file_dir
		file_name = workbench_obj._file_name
		config = workbench_obj._config
		graphs = workbench_obj._graphs
		parameter_sweeps = workbench_obj._parameter_sweeps
		attached_graphs = workbench_obj._attached_graphs
		attached_sweeps = workbench_obj._attached_sweeps
		self.the_bench_objects[id] = workbench_obj
		self.model_editor.workbench_dir = file_dir
		
		editor = self.model_editor
		
		## LOAD MODEL FILE
		model_file = str(model.split("/")[len(model.split("/"))-1])
		model_dir_tokens = model.split("/")
		model_dir = ""
		for i in range(0, len(model_dir_tokens)-1):
			model_dir += model_dir_tokens[i]+"/"
		editor.generateAndRenderModel(model_file, model_file, model_dir, model_dir)
		
		## LOAD CONFIG FILE
		config_file = str(config.split("/")[len(config.split("/"))-1])
		config_dir_tokens = config.split("/")
		config_dir = ""
		for i in range(0, len(config_dir_tokens)-1):
			config_dir += config_dir_tokens[i]+"/"
		editor.generateAndRenderConfig(config_file, config_file, config_dir, config_dir)
			
		## LOAD PARAMETER SWEEP FILE
		sweep_file = str(parameter_sweeps.split("/")[len(parameter_sweeps.split("/"))-1])
		sweep_dir_tokens = parameter_sweeps.split("/")
		sweep_dir = ""
		for i in range(0, len(sweep_dir_tokens)-1):
			sweep_dir += sweep_dir_tokens[i]+"/"
		editor.parameter_sweeper.loadParameterSweepFromFile(sweep_file, sweep_dir)
		
		## LOAD GRAPHS FILE
		graphs_file = str(graphs.split("/")[len(graphs.split("/"))-1])
		graphs_dir_tokens = graphs.split("/")
		graphs_dir = ""
		for i in range(0, len(graphs_dir_tokens)-1):
			graphs_dir += graphs_dir_tokens[i]+"/"
		editor.graph_manager.loadGraphsFromFile(graphs_file, graphs_dir)
		
		## ATTACH GRAPHS
		if attached_graphs:
			graph_ids = attached_graphs.split(",")
			for graph_id in graph_ids:
				editor.graph_manager.attachGraphObjectById(graph_id)
		
		## ATTACH SWEEPS
		if attached_sweeps:
			sweep_ids = attached_sweeps.split(",")
			for sweep_id in sweep_ids:
				editor.parameter_sweeper.attachParameterSweepObjectById(sweep_id)
		
		editor.generateMasterTree()
		editor.yes_selection = None
		editor.ensureScreen()		
		

    def saveCurrentWorkbench(self, overwrite=False, popup=None, overload="inactive"):
		screen = self.model_editor
		if popup:
			popup.dismiss()
		if not screen.master_tree:
			return
		if screen.workbench_file.replace(".json","").isspace():
			return
		self.saveWorkbench(screen.workbench_file, screen.workbench_dir, overwrite, None, overload)
					
    def saveWorkbenchFile(self, popup, overwrite=False, overload="inactive"):
		file_name = popup.file_name.text
		file_path = popup.file_name2.text
		self.saveWorkbench(file_name, file_path, overwrite, None, overload)
		popup.dismiss()
		
    def saveWorkbench(self, file_name, file_path, overwrite=False, popup=None, overload="inactive"):
		
			
		if popup:
			popup.dismiss()
				
		if file_name.startswith("/") or file_name.startswith("."):
			the_file = file_name
		else:
			the_file = file_path + file_name
			
		if not the_file.endswith(".json"):
			the_file = the_file+".json"
		
		if the_file.replace(".json","").isspace():
			return	
			
		if overload == "inactive":				
			self.model_editor.saveCurrentModel(not overwrite)
			self.model_editor.saveCurrentConfig(not overwrite)
			self.model_editor.graph_manager.saveCurrentGraphs(copy.deepcopy(file_name), overwrite)
			self.model_editor.parameter_sweeper.saveCurrentParameterSweep(copy.deepcopy(file_name), overwrite)
			
		if overload == "active":
			self.model_editor.saveCurrentModel(True)
			self.model_editor.saveCurrentConfig(True)
			self.model_editor.graph_manager.saveCurrentGraphs(copy.deepcopy(file_name), False)
			self.model_editor.parameter_sweeper.saveCurrentParameterSweep(copy.deepcopy(file_name), False)
			
		self.loadData()
		
		if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Project file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
	
				if overload == "primed":
					overload = "active"
					
				inner_grid = GridLayout()
				inner_grid.cols = 2
				
				editor = self.model_editor
				
				inner_grid2 = GridLayout()
				inner_grid2.cols = 5
				inner_grid2.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.saveWorkbench(file_name, file_path, True, popup, overload), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid2.add_widget(button)
				inner_grid2.add_widget(TransparentLabel())
				inner_grid2.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid2.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid2)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
				
		if self.isEmpty(the_file):
			return

		self.model_editor.workbench_file = file_name
		self.model_editor.workbench_dir = file_path
		
		workbench_data = []
		workbench_obj_data = {}
		self.current_bench._file_dir = the_file.replace(the_file.split("/")[len(the_file.split("/"))-1], "").replace(".json", "")
		self.current_bench._file_name = the_file.split("/")[len(the_file.split("/"))-1].replace(".json", "")
		for attr, value in self.current_bench.__dict__.iteritems():
			workbench_obj_data[attr] = value
		workbench_data.append(workbench_obj_data)
			
		save_structure = {}
		save_structure['id'] = file_name
		save_structure['data'] = workbench_data
				
		if qUtility.isFileNameEmpty(the_file):
			print "Bad file name ["+str(the_file)+"]"
			return
			
		try:
			with open(the_file, 'w') as outfile:
				json.dump(save_structure, outfile)
				print "Saved project to ["+str(the_file)+"]"
		except Exception, e:
			print "Error! Could not save the project json data file["+str(the_file)+"] - See error trace below:\n"
			print e
			alert = AlertPopup()
			alert.the_text.text = "Could not save the project json data file ["+str(the_file)+"]." 
			alert.open()
			return
    
    def generateFullPath(self):
		path = self.current_bench._file_dir+self.current_bench._file_name
		if not path.endswith(".json"):
			path = path + ".json"
		return path
		         
    def isEmpty(self, string):
		return (len(string.replace(".json","")) == 0) or (string.replace(".json","").isspace())
				
    def isExampleBench(self, the_file, the_dir):
		return (the_file in self.getListOfExampleModels()) and (the_dir == self.model_editor.example_benches_dir)
	
    def getListOfExampleModels(self):
        if self.model_editor.example_models:
			return self.model_editor.example_models
			
        self.model_editor.example_models = []
		
        with open(simbiotics_library_file) as data_file:
            the_tree = json.load(data_file)
        
        the_tree = self.model_editor.tree_manager.getEntryFrom("example_benches", the_tree)
        
        items = the_tree.get("data")
        for item in items:
			example_id = item.get("id").encode("utf-8")
			self.model_editor.example_models.append(example_id)
			
			
        if not the_tree:
            self.closePopup()
            self.open_popup("custom_"+str(key))
            print "Could not load JSON tree... so opening a custom popup for key [custom_"+str(key)+"]"
            return []
        return self.model_editor.example_models
