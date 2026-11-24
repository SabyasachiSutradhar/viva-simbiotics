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
import sys

global simbiotics
global simbiotics_library_file
global simbiotics_root

import qEasybiotics

simbiotics_library_file = qEasybiotics.simbiotics_library_file

sys.path.insert(0, 'scripts/parameter_sweep/')

from formulate import *

class ParameterSweepObject(object):
	_sweep_id = ""
	_sweep_type = ""
	_target = ""
	_range = ""
	_interval = None
	_path = ""
		
	def __init__(self, _sweep_id, _sweep_type, _target, _range, _interval, _path):
		self._sweep_id = _sweep_id
		self._sweep_type = _sweep_type
		self._target = _target
		self._range = _range
		self._interval = _interval
		self._path = _path
		
class qParameterSweeper(object):
    read_only_properties = []
    read_only_properties.append("sweep_id")
    read_only_properties.append("sweep_type")
    read_only_properties.append("target")
    read_only_properties.append("path")
    
    attached_parameter_sweep_objects = {}
    the_parameter_sweep_objects = {}
    parameter_sweep_objects = []
    
    generator = None
    json_models = {}
    current_parameter_file = ""
    
    def __init__(self, model_editor):
		self.model_editor = model_editor
		
    def refresh(self):
		self.attached_parameter_sweep_objects.clear()
		self.attached_parameter_sweep_objects = {}
		self.the_parameter_sweep_objects.clear()
		self.the_parameter_sweep_objects = {}
		del self.parameter_sweep_objects[:]
		self.parameter_sweep_objects = []
		
    def newParameterSweep(self, popup):
		the_dir = popup.the_text.text
		the_file = popup.the_text2.text
		self.createNewSweep(the_file, the_dir)
		popup.dismiss()

		
    def createNewSweep(self, sweep_file, the_dir, overwrite=False, popup=None):
        if popup:
			popup.dismiss()
			
        the_file = the_dir + sweep_file
        
        if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Sweeps file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
					
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.createNewSweep(sweep_file, the_dir, True, popup), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid.add_widget(button)
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.dismiss(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
		
        if not os.path.isdir(the_dir):
			alert = AlertPopup()
			alert.open()
			alert.the_text.text = "Could not create sweeps as the directory ["+the_dir+"] does not exist"
			alert.the_text.font_size = App.get_running_app().fontsize("subheading_font_size")
			print "...Error! Could not create sweeps as the directory ["+the_dir+"] does not exist"
			return
		
   
			
        if sweep_file.startswith("/"):
			tokens = sweep_file.split("/")
			the_dir = ""
			for i in range(len(tokens)-1):
				the_dir += tokens[i]+"/"
			sweep_file = tokens[len(tokens)-1]
					
        if not sweep_file.endswith(".json"):
			sweep_file = sweep_file+".json"
			
        self.model_editor.current_parameter_sweep_dir = the_dir	
        self.model_editor.current_parameter_file = sweep_file	
        self.current_parameter_file = the_file	

        self.attached_parameter_sweep_objects = {}
        self.the_parameter_sweep_objects = {}
        self.parameter_sweep_objects = []
    	
    def getSweep(self, sweep_id):
		for other_sweep_id, sweep in self.the_parameter_sweep_objects.iteritems():
			if other_sweep_id == sweep_id:
				return sweep
		return None
	
    def isReadOnlyProperty(self, property_id):
		return property_id in self.read_only_properties	
			
    def showParameterSweepProperties(self, button=None, *args, **kwargs):
		the_popup = self.model_editor.current_popup
		if not the_popup:
			return
		#the_popup.size_hint = (.7, .8)
		
		if hasattr(the_popup, "inner_grid"):
			grid = the_popup.inner_grid
			grid.clear_widgets()
		
		if not hasattr(self.model_editor.list_adapter, "selection"):
			return
			
		if not self.model_editor.list_adapter.selection:
			return
		sweep_id = self.model_editor.list_adapter.selection[0].text
		current_sweep = self.getSweep(sweep_id)
		
		if not current_sweep:
			return
		
		if hasattr(the_popup, "inner_grid"):
			for attr, value in current_sweep.__dict__.iteritems():
				property_label = Label(text="[i]"+str(attr[1:])+"[/i]", markup=True)
				grid.add_widget(property_label)
				text_input = MyTextInput(text=str(value), multiline=False)
				read_only = self.isReadOnlyProperty(attr[1:])
				if read_only:
					text_input.readonly = True
				else:
					property_label.text = "[b]"+str(attr[1:])+"[/b]"
					property_label.font_size = App.get_running_app().fontsize("subheading_font_size")
					
				text_input.target = current_sweep._sweep_id+"/"+str(attr)
				text_input.bind(text=self.editParameterSweepObject)
				grid.add_widget(text_input)
	
    def editParameterSweepObject(self, instance, value):
		
		tokens = instance.target.split("/")
		id_target = tokens[0]
		variable_target = tokens[len(tokens)-1]
		
		sweep_obj = self.the_parameter_sweep_objects[id_target]
		
		setattr(sweep_obj, variable_target, value);
		if variable_target == "_sweep_id":
			self.model_editor.list_adapter.data.replace(id_target, value)
			self.getSelectedSweepObject().text = value
		
		self.the_parameter_sweep_objects[sweep_obj._sweep_id] = sweep_obj
		
		self.loadParameterSweepObjects()
		self.model_editor.list_view._trigger_reset_populate()
				
    def getParameterSweepObjects(self):
		self.loadParameterSweepObjects()
		return self.parameter_sweep_objects
		
    def loadParameterSweepObjects(self):
		self.parameter_sweep_objects = []
		for sweep_id, sweep_obj in self.the_parameter_sweep_objects.iteritems():
			self.parameter_sweep_objects.append(sweep_id)
		
    def addParameterSweepObject(self):
		popup = EmptyGridPopup()
		popup.title = "Select a parameter to sweep"
		popup.size_hint = (.6, .8)
		popup.grid.cols = 1
		popup.open()
			
		tree_view = CustomTreeView()
		tree_view.size_hint_y = None
		tree_view.height = self.model_editor.height*20
		self.model_editor.tree_manager.loadJSONIntoTree(self.model_editor.model_dir+self.model_editor.model_file, [], tree_view, None, "select_parameter_button", None)
       
		scroll_view = ScrollView()
		scroll_view.add_widget(tree_view)
		scroll_view.size_hint = (1, 2)
		label = Label(text="Selected parameter: ")
		self.label = MyTextInput(text="", readonly=True)
		
		another_grid = GridLayout()
		another_grid.cols = 2
		another_grid.size_hint = (1, .25)
		
		another_grid.add_widget(label)
		another_grid.add_widget(self.label)
		
		
		popup.grid.add_widget(scroll_view)
		popup.grid.add_widget(another_grid)
		popup.grid.add_widget(Button(text="Select", size_hint=(0.5, 0.25), name="button", on_press=lambda a: self.selectParameterObject(popup)))
        
    def removeParameterSweepObject(self):
		# If a list item is selected
        if self.model_editor.list_adapter.selection:
 
            # Get the text from the item selected
            selection = self.model_editor.list_adapter.selection[0].text
 
            # Remove the matching item
            self.model_editor.list_adapter.data.remove(selection)
            if selection in self.parameter_sweep_objects:
				self.parameter_sweep_objects.remove(selection)
            del self.the_parameter_sweep_objects[selection]
            if selection in self.the_parameter_sweep_objects:
				del self.the_parameter_sweep_objects[selection]
				
            # Reset the ListView
            self.model_editor.list_view._trigger_reset_populate()
            
            self.showParameterSweepProperties()
		
    def getSelectedSweepObject(self):
		return self.model_editor.list_adapter.selection
		
	#########################################
	#########################################
	#########################################
	#########################################
	
    def attachParameterSweep(self, popup):
		data = self.getParameterSweepObjects()
		attach_popup = EmptyGridPopup()
		attach_popup.grid.cols = 1
		attach_popup.size_hint = (.6, .5)
		self.model_editor.inner_list_adapter = ListAdapter(data=data, selection_mode='single', cls=ParameterSweepObjectButton)
		self.model_editor.inner_list_view = ListView(adapter=self.model_editor.inner_list_adapter)
		attach_popup.grid.add_widget(self.model_editor.inner_list_view)
		

		attach_button = Button(text="Attach", name="button", size_hint_y=None, height=50, on_press=lambda a: self.attachParameterSweepObject(attach_popup))
		
		attach_popup.grid.add_widget(attach_button)
		attach_popup.open()
		
    def attachParameterSweepObject(self, popup):
		selected_sweep_obj = self.model_editor.inner_list_adapter.selection
		
		if not selected_sweep_obj:
			return
		sweep_id = selected_sweep_obj[0].text
		self.attachParameterSweepObjectById(sweep_id)
		if popup:
			popup.dismiss()
		self.updateAttachedParameterSweepList()
	
    def attachParameterSweepObjectById(self, sweep_id):
		sweep_id = sweep_id.encode("utf-8")
		if sweep_id == "" or sweep_id == None:
			return
		the_sweep_obj = self.the_parameter_sweep_objects.get(sweep_id)
		if not the_sweep_obj:
			return
		self.attached_parameter_sweep_objects[sweep_id] = the_sweep_obj
		print "Attached parameter sweep ["+sweep_id+", "+str(the_sweep_obj)+"]"
		
				
    def dettachParameterSweep(self, popup):
		# If a list item is selected
		if self.model_editor.attached_list_adapter.selection:
			# Get the text from the item selected
			selection = self.model_editor.attached_list_adapter.selection[0].text
			
			# Remove the matching item
			if selection in self.model_editor.attached_list_adapter.data:
				self.model_editor.attached_list_adapter.data.remove(selection)
 
			# Reset the ListView
			self.model_editor.attached_list_view._trigger_reset_populate()
			del self.attached_parameter_sweep_objects[selection]
			
			self.updateAttachedParameterSweepList()
		
    def generateModelsForParameterSweep(self, popup):
		#separate_models = popup.separate_models.active
		self.json_models = {}
		self.generator = ParameterGenerator()
		self.generator.setConfig(self.model_editor.config_dir+self.model_editor.config_file)
		
		#if separate_models:
		#	for sweep_id, sweep_obj in self.attached_parameter_sweep_objects.iteritems():
		#		#sweep_obj = self.the_parameter_sweep_objects[sweep_id]
		#		
		#		the_target = sweep_obj._target
		#		the_range = sweep_obj._range
		#		the_interval = sweep_obj._interval
		#		the_path = sweep_obj._path
		#		
		#		range_array = self.interpretRange(the_range, the_interval)
		#		
		#		self.createAllModelFiles(self.model_editor.model_dir+self.model_editor.model_file, the_target, the_path, range_array)
		#else:		

		self.generator.setModelEditor(self.model_editor)
		self.generator.setJavaModel(False)
		self.generator.setJSONPath(self.model_editor.model_dir)
		self.generator.setModelName(self.model_editor.model_file.replace(".json", ""))
		sweeps = {}
		previous_sweep = None
		
		for sweep_id, sweep_obj in self.attached_parameter_sweep_objects.iteritems():
			#sweep_obj = self.the_parameter_sweep_objects[sweep_id]
			the_target = sweep_obj._target
			the_range = sweep_obj._range
			the_interval = sweep_obj._interval
			the_path = sweep_obj._path
			new_sweep = ParameterSweeper(the_target, the_target, the_range, the_interval)
			new_sweep.setPath(the_path)
			if len(sweeps) == 0:
				self.generator.setRootParameter(new_sweep)
			else:
				previous_sweep.addChild(new_sweep)
			previous_sweep = new_sweep
			sweeps[sweep_id] = new_sweep
		
		if len(sweeps) == 0:
			print "Error - No parameter sweep objects attached!"
			alert = AlertPopup()
			alert.the_text.text = "There are no parameter sweep objects attached"
			alert.open()
			return
			
		self.generator.createParameterFiles()

		
    def createAllModelFiles(self, original_model_file, the_target, the_path, range_array):
		directory = original_model_file.replace(".json", "")
		directory = directory +"_sweep"
		stripped_file_name = original_model_file.split("/")[len(original_model_file.split("/"))-1].replace(".json", "")
		
		
		if not os.path.exists(directory):
			os.makedirs(directory)
			
		full_path = str(the_path)+str(the_target)
		original_value = self.model_editor.tree_manager.getEntryData(full_path)
		
		parent = self.model_editor.tree_manager.getEntry(the_path[:-1])
		for value in range_array:
			original_model_file.replace(".json", "")
			descriptor = "_"+the_path.split("/")[len(the_path.split("/"))-2]+"_"+the_target+"_"+str(value).replace(".", "p")
			model_file_name = directory+"/"+stripped_file_name+descriptor+".json"
			model_file_name += ".json"
			self.model_editor.tree_manager.updateEntryIn(full_path, value, self.model_editor.model_tree['data'])

			self.model_editor.model_editor.saveModelFileAs(model_file_name, "")
			self.json_models[model_file_name] = self.model_editor.parameter_sweep_results_dir+stripped_file_name+descriptor+"/"
			
		## after generating all the modified files for the parameter sweep,
		## reset the value to the original
		self.model_editor.tree_manager.updateEntryIn(full_path, original_value, self.model_editor.model_tree['data'])
		self.model_editor.model_editor.saveModelFileAs(self.model_editor.model_tree, original_model_file)
		
		
			
    def runModelsForParameterSweep(self, popup, warning=None):
		parallel_models = popup.parallel_models.active
		#plot_graphs = popup.plot_graphs.active
		simbiotics.halt = False
		
		self.model_editor.stored_model_dir = self.model_editor.model_dir
		self.model_editor.stored_model_file = self.model_editor.model_file
		
		## DISMISS THE WARNING AND RUN (this is called once they select 'yes' from the PARALLEL jobs warning)
		if warning:
			warning.dismiss()
		
		## GENERATE THE MODELS FOR THE FULL SWEEP
		if not warning:
			self.generateModelsForParameterSweep(popup)
						
		## IF RUNNING PARALLEL JOBS, SHOW A WARNING FIRST
		if parallel_models == True and not warning:
			n_jobs = str(len(self.json_models))
			
			app = App.get_running_app()
			the_popup = EmptyGridPopup()
			the_popup.grid.cols = 1
			the_popup.size_hint = (0.8, 0.4)
			the_popup.title = "Warning! Parallel jobs may overload your machine."
			the_popup.grid.add_widget(Label(font_size=app.fontsize("subsubheading_font_size"), markup=True, text="[b]This may overload your machine if you do not have enough RAM[/b]. [i]There are [b]"+n_jobs+"[/b] simulations[/i]."))
			the_popup.grid.add_widget(Label(font_size=app.fontsize("label_font_size"), text="Try running a single simulation and see how much RAM it uses before considering to run many simulations in parallel.\nAlternatively you can run them sequentially by setting 'Run all models in parallel?' to OFF (False)."))
			the_popup.grid.add_widget(Label(font_size=app.fontsize("subheading_font_size"), text="Are you sure you want to run all simulations in parallel?"))
			inner_grid = GridLayout()
			inner_grid.cols = 2
			inner_grid.add_widget(Button(font_size=app.fontsize("subsubheading_font_size"), text="Yes, run them!", on_press=lambda a: self.runModelsForParameterSweep(popup, the_popup), background_color=[0.45, 0.45, 0.52, 0.7]))
			inner_grid.add_widget(Button(font_size=app.fontsize("subsubheading_font_size"), text="No, get me outta here!", on_press=lambda a: the_popup.dismiss(), background_color=[0.45, 0.45, 0.52, 0.7]))
			the_popup.grid.add_widget(inner_grid)
			the_popup.open()
			return
			
		for model, results_dir in self.json_models.iteritems():
			if simbiotics.halt:
				break
			the_parameter_file = ""
			data = []
			data.append(model)
			data.append(self.generator.config)
			data.append(the_parameter_file)
			data.append(results_dir)
			data.append(self.model_editor.xms)
			data.append(self.model_editor.xmx)			
			simbiotics.runSimbiotics(data, parallel_models, False)
			
	
		self.model_editor.model_dir = self.model_editor.stored_model_dir
		self.model_editor.model_file = self.model_editor.stored_model_file
		
		#if plot_graphs:
		#	info = {}
		#	all_dirs = []
		#	for a_dir in self.json_models.values():
		#		all_dirs.append(a_dir.replace("results/", ""))
		#		
		#	info["all_dirs"] = all_dirs
		#	if parallel_models:
		#		info["live"] = True
		#	else:
		#		info["live"] = False	
		#	self.model_editor.runAndAnalyseMultiGraph(None, info, False)
			
		#self.model_editor.model_dir = self.model_editor.stored_model_dir
		#self.model_editor.model_file = self.model_editor.stored_model_file
		
    def frange(self, start, stop, step, equal_to=False):
		i = start
		if equal_to:
			while i <= stop:
				yield i
				i += step
		else:
			while i < stop:
				yield i
				i += step
			
    def interpretRange(self, the_range, the_interval):
		try:
			tokens = the_range.split(",")
			values = []
			if len(tokens) > 1:
				for a_value in tokens:
					values.append(a_value.replace("[", "").replace("]", ""))
			else:
				tokens = the_range.split("-")
				lower_bounds = float(tokens[0].replace("[","").replace("]",""))
				upper_bounds = float(tokens[1].replace("[","").replace("]",""))
				the_interval = float(the_interval)
				
				for i in self.frange(lower_bounds, upper_bounds, the_interval, True):
					values.append(i)
			return values	
		except:
			print "Error! Could not interpret range"
			alert = AlertPopup()
			alert.the_text.text = "Could not interpret range '"+str(the_range)+"' - valid formats should follow the form '[1,2,3]' and '[1-3]'"
			alert.open()
			return
			return []	

    def getAttachedParameterSweepObjects(self):
		return self.attached_parameter_sweep_objects
		
    def updateAttachedParameterSweepList(self):
		self.model_editor.attached_list_adapter.data = []
		for sweep_id, sweep_obj in self.attached_parameter_sweep_objects.iteritems():
			self.model_editor.attached_list_adapter.data.append(sweep_id)
		self.model_editor.attached_list_view._trigger_reset_populate()
		
    def checkIfSelectableParameter(self, the_key, the_data):
		if not the_data:
			return False
			
		if isinstance(the_data, basestring):
			return False
		if isinstance(the_data, bool):
			return False
		if isinstance(the_data, int) or isinstance(the_data, float):
			return True
			
		for data in the_data:
			if not data or not isinstance(data, basestring) or not isinstance(data, int) or not isinstance(data, float) or not isinstance(data, bool):
				return False
				
		return True 	
			
    def selectParameter(self, button):
		path = button.path
		text = button.text
		
		parameter = text.split(":")[0]
		value = text.split(":")[1]
		
		self.label.text = str(parameter)
		self.label.full_path = path
		#self.the_range.text = "[]"
			
    def selectParameterObject(self, popup):
		parameter = self.label.text
		full_path = self.label.full_path
		#the_range = self.the_range.text
		sweep_type = "parameter_sweep"
		
		if parameter == "":
			print "No parameter was selected"
			popup.dismiss()
			return
		
		new_obj = ParameterSweepObject(parameter+"_sweep", sweep_type, parameter, "", "", full_path)
        
		new_id = new_obj._sweep_id + "_" + str(len(self.model_editor.list_adapter.data))
		new_obj._sweep_id = new_id
        
		self.the_parameter_sweep_objects[new_id] = new_obj
		
        # Reset the ListView
		self.model_editor.list_adapter.data.append(new_id)
		self.model_editor.list_view._trigger_reset_populate()
		
		app = App.get_running_app()
		popup.dismiss()
		
		popup = EmptyGridPopup()
		popup.size_hint = (0.7, 0.2)
		
		popup.grid.cols = 1
		popup.grid.add_widget(Label(text="Do you want to sweep across a range of values a regular interval or would you like to define each value yours?", font_size=app.fontsize("label_font_size")))
		an_inner_grid = GridLayout()
		an_inner_grid.cols = 2
		popup.grid.add_widget(an_inner_grid)
		
		an_inner_grid.add_widget(Button(text="Range with interval", font_size=app.fontsize("label_font_size"), on_press=lambda a:self.showRangeWithInterval(popup, new_obj)))
		an_inner_grid.add_widget(Button(text="List of values", font_size=app.fontsize("label_font_size"), on_press=lambda a:self.showListOfValues(popup, new_obj)))

		popup.open()
   
    def showRangeWithInterval(self, popup, new_obj):
		app = App.get_running_app()
		popup.dismiss()	
		popup = EmptyGridPopup()
		popup.size_hint = (0.5, 0.35)
		
		popup.grid.add_widget(Label(text="Set the min, max and interval values for your range", font_size=app.fontsize("label_font_size")))
		an_inner_grid = GridLayout()
		an_inner_grid.cols = 2
		
		text_input = TextInput(text="", font_size=app.fontsize("label_font_size"))
		an_inner_grid.add_widget(Label(text="min", font_size=app.fontsize("label_font_size")))
		an_inner_grid.add_widget(text_input)
		
		text_input2 = TextInput(text="", font_size=app.fontsize("label_font_size"))
		an_inner_grid.add_widget(Label(text="max", font_size=app.fontsize("label_font_size")))
		an_inner_grid.add_widget(text_input2)
		
		text_input3 = TextInput(text="", font_size=app.fontsize("label_font_size"))
		an_inner_grid.add_widget(Label(text="interval", font_size=app.fontsize("label_font_size")))
		an_inner_grid.add_widget(text_input3)
		
		an_inner_grid.add_widget(TransparentLabel())
		an_inner_grid.add_widget(Button(text="Select", font_size=app.fontsize("button_font_size"), on_press=lambda a: self.defineRangeWithInterval(popup, new_obj, text_input.text, text_input2.text, text_input3.text)))
		
		popup.grid.add_widget(an_inner_grid)
		
		popup.open()
		
    def defineRangeWithInterval(self, popup, new_obj, min, max, interval):
		app = App.get_running_app()	
		
		new_obj._range = "["+min+"-"+max+"]"
		new_obj._interval = interval
		
		popup.dismiss()
		self.showParameterSweepProperties()
		
    def showListOfValues(self, popup, new_obj):
		app = App.get_running_app()
		popup.dismiss()	
		popup = EmptyGridPopup()
		popup.size_hint = (0.5, 0.2)
		popup.grid.cols = 1
		popup.grid.add_widget(Label(text="Enter your list of values, with each value separated by a comma", font_size=app.fontsize("label_font_size")))
		an_inner_grid = GridLayout()
		an_inner_grid.cols = 2
		
		text_input = TextInput(text="", font_size=app.fontsize("label_font_size"))
		an_inner_grid.add_widget(Label(text="values", font_size=app.fontsize("label_font_size")))
		an_inner_grid.add_widget(text_input)
		
		an_inner_grid.add_widget(TransparentLabel())
		an_inner_grid.add_widget(Button(text="Select", font_size=app.fontsize("button_font_size"), on_press=lambda a: self.defineListOfValues(popup, new_obj, text_input.text)))
		
		popup.grid.add_widget(an_inner_grid)
		
		popup.open()
		
    def defineListOfValues(self, popup, new_obj, list):
		app = App.get_running_app()
		
		new_obj._range = "["+list.replace(" ","")+"]"
		new_obj._interval = ""
		
		popup.dismiss()
		self.showParameterSweepProperties()
			
		
	########################################################################
	########################################################################
	########################################################################
	########################################################################
	
    def loadParameterSweepFile(self, popup):
		file_name = popup.the_text.text
		file_path = popup.the_text2.text
		self.loadParameterSweepFromFile(file_name, file_path)
		popup.dismiss()
		
    def loadParameterSweepFromFile(self, file_name, file_path):
		screen = App.get_running_app().root.get_screen("model_edit")
		if file_name.startswith("/") or file_name.startswith("."):
			the_file = file_name
			screen.current_parameter_sweep_dir = file_name.split("/")[:-1]
		else:
			the_file = file_path + file_name
			screen.current_parameter_sweep_dir = file_path
			
		if not the_file.endswith(".json"):
			the_file = the_file+".json"
			
		self.current_parameter_file = the_file
		screen.current_parameter_sweep_dir = file_path
		screen.current_parameter_sweep_file = the_file.split("/")[-1]
		
		
		if self.isEmpty(the_file):
			return
			
		print "Loading parameter sweep file ["+the_file+"]"
		load_structure = {}
		try:
			with open(the_file) as data_file:
				load_structure = json.load(data_file)
		except Exception:
			print "Error! Could not load the parameter sweep json data file["+str(file_name)+"] - It either doesn't exist or is malformed."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the parameter sweep json data file["+str(file_name)+"] - It either doesn't exist or is malformed."
			alert.open()
			return
		
		parameter_objs = load_structure.get('data')
		if(parameter_objs == None):
			print "Error! Could not load the parameter sweep json data file["+str(the_file)+"] - It is malformed."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the parameter sweep json data file["+str(file_name)+"] - It is malformed."
			alert.open()
			return
			
		self.the_parameter_sweep_objects = {}
		try:
			for obj in parameter_objs:
				_sweep_id = obj["_sweep_id"]
				_sweep_type = obj["_sweep_type"]
				_target = obj["_target"]
				_range = obj["_range"]
				_interval = obj["_interval"]
				_path = obj["_path"]
				new_obj = ParameterSweepObject(_sweep_id, _sweep_type, _target, _range, _interval, _path)
				self.the_parameter_sweep_objects[_sweep_id] = new_obj
		except Exception:
			print "Error! Could not load the parameter sweep json data file["+str(the_file)+"] - The file is malformed (its contents do not describe parameter sweep objects)."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the parameter sweep json data file["+str(the_file)+"] - The file is malformed (its contents do not describe parameter sweep objects)."
			alert.open()
			return
			
    def saveCurrentParameterSweep(self, workbench_id=None, overwrite=False):
		self.saveParameterSweep(self.current_parameter_file, "", workbench_id, overwrite)
			
    def saveParameterSweepFile(self, popup):
		file_name = popup.file_name.text
		file_path = popup.file_name2.text
		self.saveParameterSweep(file_name, file_path)
		popup.dismiss()
		
    def saveParameterSweep(self, file_name, file_path, workbench_id=None, overwrite=False, popup=None):
		if popup:
			popup.dismiss()
			
		if file_name.startswith("/") or file_name.startswith("."):
			the_file = file_name
		else:
			the_file = file_path + file_name
		
			
		if len(the_file) == 0:
			cancel = True
			if workbench_id:
				if len(self.the_parameter_sweep_objects) > 0:
					the_file = "my_simbiotics/parameter_sweeps/"+workbench_id.replace(".json","")+"_sweeps.json"
					cancel = False
			if cancel:
				return
				
		if not the_file.endswith(".json"):
			the_file = the_file+".json"
			
		if self.isEmpty(the_file.split("/")[-1]):
			return
			
		if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Sweeps file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
				
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.saveParameterSweep(file_name, file_path, None, True, popup), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid.add_widget(button)
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
					
		self.current_parameter_file = the_file
		self.model_editor.current_parameter_sweep_dir = "/".join(the_file.split("/")[:-1])+"/"
		self.model_editor.current_parameter_sweep_file = the_file.split("/")[-1]
		
		sweep_data = self.generateSaveData()
		save_structure = {}
		save_structure['id'] = the_file
		save_structure['data'] = sweep_data
		
		self.saveParameterSweepFileAs(self.model_editor.current_parameter_sweep_file, self.model_editor.current_parameter_sweep_dir, save_structure)

    def generateSaveData(self):
		sweep_data = []
		for sweep_id, sweep_obj in self.the_parameter_sweep_objects.iteritems():
			sweep_obj_data = {}
			for attr, value in sweep_obj.__dict__.iteritems():
				sweep_obj_data[attr] = value
			sweep_data.append(sweep_obj_data)
		return sweep_data        
		
    def saveParameterSweepFileAs(self, sweep_file, sweep_dir, save_structure=None):
		the_file = sweep_dir + sweep_file
		if not save_structure:
			sweep_data = self.generateSaveData()
			save_structure = {}
			save_structure['id'] = the_file
			save_structure['data'] = sweep_data
		self.model_editor.current_parameter_sweep_dir = sweep_dir
		self.model_editor.current_parameter_sweep_file = sweep_file
		self.current_parameter_file = the_file
		
				
		if qUtility.isFileNameEmpty(the_file):
			print "Bad file name ["+str(the_file)+"]"
			return
			
		try:
			with open(the_file, 'w') as outfile:
				json.dump(save_structure, outfile)
				print "Saved parameter sweeps to ["+str(the_file)+"]"
		except:
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "There was an error saving the parameter sweep file as [ "+str(the_file)+" ] doesn't exist"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
			
    def isEmpty(self, string):
		return (len(string.replace(".json","")) == 0) or (string.replace(".json","").isspace())
		
    def getSweepsString(self):
		return ",".join(self.the_parameter_sweep_objects.keys())
		
    def getAttachedSweepsString(self):
		return ",".join(self.attached_parameter_sweep_objects)
		
    def generateFullPath(self):
		if self.isEmpty(self.current_parameter_file):
			return ""
		if self.current_parameter_file == self.model_editor.current_parameter_sweep_dir:
			return ""
		return self.current_parameter_file
    
    def generateFileName(self):
		return self.current_parameter_file.split("/")[len(self.current_parameter_file.split("/"))-1]
		
