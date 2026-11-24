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
global simbiotics_library_file
global simbiotics_root

import qEasybiotics

simbiotics_library_file = qEasybiotics.simbiotics_library_file

class GraphObject(object):
	
	_graph_id = ""
	_graph_type = ""
	_target = ""
	_file = ""
	_path = ""
	_y_ids = None
	_x_id = None
		
	def __init__(self, _graph_id, _graph_type, _target, _file, _path, _x_id, _y_ids):
		self._graph_id = _graph_id
		self._graph_type = _graph_type
		self._target = _target
		self._file = _file
		self._path = _path
		self._y_ids = _y_ids
		self._x_id = _x_id
		
class qGraphManager(object):
    read_only_properties = []
    read_only_properties.append("graph_id")
    read_only_properties.append("graph_type")
    read_only_properties.append("target")
    read_only_properties.append("path")
    read_only_properties.append("file")
	    
    attached_graph_objects = {}
    the_graph_objects = {}
    graph_objects = []
    
    current_graphs_file = ""
    
    def __init__(self, model_editor):
		self.model_editor = model_editor
		
    def refresh(self):
		self.attached_graph_objects.clear()
		self.attached_graph_objects = {}
		self.the_graph_objects.clear()
		self.the_graph_objects = {}
		del self.graph_objects[:]
		self.graph_objects = []
	
    def newGraphs(self, popup):
		the_dir = popup.the_text.text
		the_file = popup.the_text2.text
		self.createNewGraphs(the_file, the_dir)
		popup.dismiss()

		
    def createNewGraphs(self, graphs_file, the_dir, overwrite=False, popup=None):
        if popup:
			popup.dismiss()
			
        the_file = the_dir + graphs_file
        
        if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Graphs file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
					
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.createNewGraphs(graphs_file, the_dir, True, popup), background_color=[0.6, 0.58, 0.65, 0.75])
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
			alert.the_text.text = "Could not create graphs as the directory ["+the_dir+"] does not exist"
			alert.the_text.font_size = App.get_running_app().fontsize("subheading_font_size")
			print "...Error! Could not create graphs as the directory ["+the_dir+"] does not exist"
			return
		
   
			
        if graphs_file.startswith("/"):
			tokens = graphs_file.split("/")
			the_dir = ""
			for i in range(len(tokens)-1):
				the_dir += tokens[i]+"/"
			graphs_file = tokens[len(tokens)-1]
					
        if not graphs_file.endswith(".json"):
			graphs_file = graphs_file+".json"
			
        self.model_editor.current_graphs_dir = the_dir	
        self.model_editor.current_graphs_file = graphs_file	
        self.current_graphs_file = the_file	
        
        self.attached_graph_objects = {}
        self.the_graph_objects = {}
        self.graph_objects = []
    
		
					
    def getGraph(self, graph_id):
		for other_graph_id, graph in self.the_graph_objects.iteritems():
			if other_graph_id == graph_id:
				return graph
		return None
	
    def isReadOnlyProperty(self, property_id):
		return property_id in self.read_only_properties	
		
    def showGraphProperties(self, button=None, *args, **kwargs):
		the_popup = self.model_editor.current_popup
		if not the_popup:
			return
		
		if hasattr(the_popup, "inner_grid"):
			grid = the_popup.inner_grid
			grid.clear_widgets()
		
		if not hasattr(self.model_editor.list_adapter, "selection"):
			return
			
		if not self.model_editor.list_adapter.selection:
			return
		graph_id = self.model_editor.list_adapter.selection[0].text
		current_graph = self.getGraph(graph_id)
		
		if not current_graph:
			return
		
		app = App.get_running_app()
		if hasattr(the_popup, "inner_grid"):
			for attr, value in current_graph.__dict__.iteritems():
				property_label = Label(text="[i]"+str(attr[1:])+"[/i]", markup=True)
				grid.add_widget(property_label)
				text_input = MyTextInput(text=str(value), multiline=False)
				read_only = self.isReadOnlyProperty(attr[1:])
				if read_only:
					text_input.readonly = True
					grid.add_widget(text_input)
				else:
					property_label.text = "[b]"+str(attr[1:])+"[/b]"
					property_label.font_size = App.get_running_app().fontsize("subheading_font_size")
					inner_grid = GridLayout()
					inner_grid.cols = 3
					info = {}
					info["target"] = current_graph
					if attr[1:] == "x_id":
						inner_grid.cols = 4
						inner_grid.add_widget(text_input)
						inner_grid.add_widget(Button(text="...", on_press=lambda a: app.root.get_screen("model_edit").open_popup("focus_graph_property_x", info), background_color=[0.6, 0.58, 0.65, 0.75]))
						
					if attr[1:] == "y_ids":
						inner_grid.cols = 4	
						inner_grid.add_widget(text_input)
						inner_grid.add_widget(Button(text="...", on_press=lambda a: app.root.get_screen("model_edit").open_popup("focus_graph_property_y", info), background_color=[0.6, 0.58, 0.65, 0.75]))
					grid.add_widget(inner_grid)	
				text_input.target = current_graph._graph_id+"/"+str(attr)
				text_input.bind(text=self.editGraphObject)
	
    def editGraphObject(self, instance, value):
		tokens = instance.target.split("/")
		id_target = tokens[0]
		variable_target = tokens[len(tokens)-1]
		
		graph_obj = self.the_graph_objects[id_target]
		
		setattr(graph_obj, variable_target, value);
		if variable_target == "_graph_id":
			self.model_editor.list_adapter.data.replace(id_target, value)
			self.getSelectedGraphObject().text = value
		
		self.the_graph_objects[graph_obj._graph_id] = graph_obj
		
		self.loadGraphObjects()
		self.model_editor.list_view._trigger_reset_populate()
				
    def getGraphObjects(self):
		self.loadGraphObjects()
		return self.graph_objects
		
    def loadGraphObjects(self):
		self.graph_objects = []
		for graph_id, graph_obj in self.the_graph_objects.iteritems():
			self.graph_objects.append(graph_id)
		
    def addGraphObject(self):
		popup = EmptyGridPopup()
		popup.title = "Select an exporter to plot a graph from"
		popup.size_hint = (.6, .8)
		popup.grid.cols = 1
		popup.open()
			
		tree_view = CustomTreeView()
		tree_view.size_hint_y = None
		tree_view.height = self.model_editor.height*20
		self.model_editor.tree_manager.loadJSONIntoTree(self.model_editor.model_dir+self.model_editor.model_file, [], tree_view, "exporters", "select_graph_button", 1)
       
		scroll_view = ScrollView()
		scroll_view.add_widget(tree_view)
		scroll_view.size_hint = (1, 2)
		label = Label(text="Selected exporter: ", font_size=App.get_running_app().fontsize("label_font_size"))
		self.label = MyTextInput(text="", readonly=True, font_size=App.get_running_app().fontsize("input_font_size"))
		
		another_grid = GridLayout()
		another_grid.cols = 2
		another_grid.size_hint = (1, .25)
		
		another_grid.add_widget(label)
		another_grid.add_widget(self.label)
		
		self.graph_name = ""
		another_grid.add_widget(Label(text="Graph name: ", font_size=App.get_running_app().fontsize("label_font_size")))
		the_input = MyTextInput(text="", font_size=App.get_running_app().fontsize("input_font_size"))
		the_input.bind(text=self.setGraphName)
		another_grid.add_widget(the_input)
		
		popup.grid.add_widget(scroll_view)
		popup.grid.add_widget(another_grid)

		popup.grid.add_widget(Button(text="Select", font_size=App.get_running_app().fontsize("button_font_size"), size_hint=(0.5, 0.25), name="button", on_press=lambda a: self.selectGraphObject(popup)))
    
    def setGraphName(self, instance, value):
		self.graph_name = value  
			 
    def removeGraphObject(self):
		# If a list item is selected
        if self.model_editor.list_adapter.selection:
 
            # Get the text from the item selected
            selection = self.model_editor.list_adapter.selection[0].text
 
            # Remove the matching item
            self.model_editor.list_adapter.data.remove(selection)
            if selection in self.graph_objects:
				self.graph_objects.remove(selection)
            del self.the_graph_objects[selection]
            if selection in self.attached_graph_objects:
				del self.attached_graph_objects[selection]
				
 
            # Reset the ListView
            self.model_editor.list_view._trigger_reset_populate()
            
            self.showGraphProperties()
		
    def getSelectedGraphObject(self):
		return self.model_editor.list_adapter.selection
		
	#########################################
	#########################################
	#########################################
	#########################################
	
    def attachGraph(self, popup):
		data = self.getGraphObjects()
		attach_popup = EmptyGridPopup()
		attach_popup.grid.cols = 1
		attach_popup.size_hint = (.6, .5)
		self.model_editor.inner_list_adapter = ListAdapter(data=data, selection_mode='single', cls=GraphObjectButton)
		self.model_editor.inner_list_view = ListView(adapter=self.model_editor.inner_list_adapter)
		attach_popup.grid.add_widget(self.model_editor.inner_list_view)
		

		attach_button = Button(text="Attach", name="button", size_hint_y=None, height=50, on_press=lambda a: self.attachGraphObject(attach_popup))
		
		attach_popup.grid.add_widget(attach_button)
		attach_popup.open()
		
    def attachGraphObject(self, popup=None):
		selected_graph_obj = self.model_editor.inner_list_adapter.selection
		
		if not selected_graph_obj:
			return
		graph_id = selected_graph_obj[0].text
		self.attachGraphObjectById(graph_id)
		if popup:
			popup.dismiss()
		self.updateAttachedGraphList()
	
    def attachGraphObjectById(self, graph_id):	
		graph_id = graph_id.encode("utf-8")
		if graph_id == "" or graph_id == None:
			return
		the_graph_obj = self.the_graph_objects.get(graph_id)
		if not the_graph_obj:
			return
		self.attached_graph_objects[graph_id] = the_graph_obj
		print "Attached ["+graph_id+", "+str(the_graph_obj)+"]"
		
    def dettachGraph(self, popup):
		# If a list item is selected
		if self.model_editor.attached_graph_list_adapter.selection:
			# Get the text from the item selected
			selection = self.model_editor.attached_graph_list_adapter.selection[0].text
			
			# Remove the matching item
			if selection in self.model_editor.attached_graph_list_adapter.data:
				self.model_editor.attached_graph_list_adapter.data.remove(selection)
 
			# Reset the ListView
			self.model_editor.attached_graph_list_view._trigger_reset_populate()
			del self.attached_graph_objects[selection]
			self.updateAttachedGraphList()
		
    def createAllModelFiles(self, original_model_file, the_target, the_path, range_array):
		directory = original_model_file.replace(".json", "")
		directory = directory +"_sweep"
		
		if not os.path.exists(directory):
			os.makedirs(directory)
			
		full_path = str(the_path)+str(the_target)
		original_value = self.model_editor.getEntryData(full_path)
		
		parent = self.model_editor.getEntry(the_path[:-1])
		for value in range_array:
			original_model_file.replace(".json", "")
			model_file_name = original_model_file+"_"+the_target+"_"+str(value).replace(".", "p")
			model_file_name += ".json"
			self.model_editor.tree_manager.updateEntryIn(full_path, value, self.model_editor.model_tree['data'])
			self.model_editor.saveModelFileAs(self.model_editor.model_tree, model_file_name)
			
		self.model_editor.tree_manager.updateEntryIn(full_path, original_value, self.model_editor.model_tree['data'])
		
    def getAttachedGraphObjects(self):
		return self.attached_graph_objects
		
    def updateAttachedGraphList(self):
		self.model_editor.attached_graph_list_adapter.data = []
		for graph_id, graph_obj in self.attached_graph_objects.iteritems():
			self.model_editor.attached_graph_list_adapter.data.append(graph_id)
		self.model_editor.attached_graph_list_view._trigger_reset_populate()
		
    def checkIfSelectableExporter(self, the_key, the_data):
		if not the_data:
			return False
			
		if the_key == "exporters":
			return False
			
		for item in the_data:
			if item.get("id") == "exporter_type":
				if not item.get("data") == "sampler":
					return False
				
		return True 	
			
    def selectGraph(self, button):
		self.label.text = str(button.text)
		self.label.full_path = button.path
			
    def selectGraphObject(self, popup):
		exporter = self.label.text
		full_path = self.label.full_path
		#the_range = self.the_range.text
		graph_type = "line_graph"
		
		the_key = full_path+exporter
		
		if not the_key:
			popup.dismiss()
			alert = EmptyGridPopup()
			alert.open()
			alert.grid.cols = 1
			alert.size_hint = (0.5, 0.3)
				
			app = App.get_running_app()
				
			label = Label(text="You need to select one of the exporters, if there are none showing then you can define them in the model", font_size=app.fontsize("subheading_font_size"))

			alert.grid.add_widget(label)

			return
			
		a_file_path = self.model_editor.tree_manager.getEntryDataFrom(the_key+"/file_path", self.model_editor.model_tree)
		a_file_extension = self.model_editor.tree_manager.getEntryDataFrom(the_key+"/file_extension", self.model_editor.model_tree)
		
		if a_file_path == "":
			a_file_path = qUtility.getResultsDirectory()

		try:
			exporter_file = a_file_path+exporter+a_file_extension
		except:
			print "No graph selected"
			popup.dismiss()
			return
			
		new_obj = GraphObject(exporter+"_graph", graph_type, exporter, exporter_file, full_path, "", "")
        
		if self.graph_name == "":
			new_id = new_obj._graph_id + "_" + str(len(self.model_editor.list_adapter.data))
		else:
			new_id = self.graph_name
			
		new_obj._graph_id = new_id
        
		self.the_graph_objects[new_id] = new_obj
		
        # Reset the ListView
		self.model_editor.list_adapter.data.append(new_id)
		self.model_editor.list_view._trigger_reset_populate()
		
		app = App.get_running_app()
		popup.dismiss()
		popup = EmptyGridPopup()
		popup.size_hint = (None, None)
		popup.width = 700
		popup.height = 500
		
		##### X AXIS
		popup.grid.cols = 1
		popup.grid.add_widget(Label(text="What data do you want to plot on the X axis?", font_size=app.fontsize("label_font_size")))
		an_inner_grid = GridLayout()
		an_inner_grid.cols = 2
		
		sample_titles = self.resolveSampleTitles(the_key)
		
		text_input = TextInput(text="", font_size=app.fontsize("label_font_size"))
		spinner = SpinnerWithTarget(text="...", font_size=app.fontsize("label_font_size"), values=sample_titles, background_color=[0.6, 0.58, 0.65, 0.75])
		spinner.target = text_input
		spinner.bind(text=app.root.get_screen("model_edit").spinnerSelection)
		an_inner_grid.add_widget(text_input)
		an_inner_grid.add_widget(spinner)
		popup.grid.add_widget(an_inner_grid)
		popup.grid.add_widget(TransparentLabel())
		
		## Y AXIS
		popup.grid.add_widget(Label(text="What data do you want to plot on the Y axis? (can be more than one)", font_size=app.fontsize("label_font_size")))
		
		an_inner_grid2 = GridLayout()
		an_inner_grid2.cols = 2
		
		text_input2 = TextInput(text="", font_size=app.fontsize("label_font_size"))
		spinner2 = SpinnerWithTarget(text="...", font_size=app.fontsize("label_font_size"), values=sample_titles, background_color=[0.6, 0.58, 0.65, 0.75])
		spinner2.target = text_input2
		spinner2.bind(text=app.root.get_screen("model_edit").spinnerSelectionConcat)
		an_inner_grid2.add_widget(text_input2)
		an_inner_grid2.add_widget(spinner2)
		popup.grid.add_widget(an_inner_grid2)
		popup.grid.add_widget(TransparentLabel())
		
		
		## SELECT BUTTON
		another_grid = GridLayout()
		another_grid.cols = 3
		another_grid.add_widget(TransparentLabel())
		another_grid.add_widget(Button(text="Select", font_size=app.fontsize("button_font_size"), on_press=lambda a: self.defineAxes(new_obj, text_input.text, text_input2.text, popup)))
		popup.grid.add_widget(another_grid)
		

		popup.open()
		
		
    def defineAxes(self, graph_obj, x, ys, popup):
		graph_obj._x_id = x
		graph_obj._y_ids = ys
		popup.dismiss()
		
			
    def resolveSampleTitles(self, the_key):
		the_key = the_key+"/samples"
		all_samples = self.model_editor.tree_manager.getEntryDataFrom(the_key, self.model_editor.model_tree)
		
		sample_titles = []
		for sample in all_samples:
			data = sample.get("data")
			for item in data:
				if item.get("id") == "title":
					sample_titles.append(item.get("data"))
			
		return sample_titles
		
		
	########################################################################
	########################################################################
	########################################################################
	########################################################################
	
		
    def loadGraphsFile(self, popup):
		file_name = popup.the_text.text
		file_path = popup.the_text2.text
		self.loadGraphsFromFile(file_name, file_path)
		popup.dismiss()
		
    def loadGraphsFromFile(self, file_name, file_path):
		screen = App.get_running_app().root.get_screen("model_edit")
		
		if file_name.startswith("/") or file_name.startswith("."):
			the_file = file_name
			screen.current_graphs_dir = file_name.split("/")[:-1]
		else:
			the_file = file_path + file_name
			screen.current_graphs_dir = file_path
			
		if not the_file.endswith(".json"):
			the_file = the_file+".json"
			
		
		print "the file: " + the_file
		self.current_graphs_file = the_file
		
		screen.current_graphs_dir = file_path
		screen.current_graphs_file = the_file.split("/")[-1]
		print "file: " + screen.current_graphs_file
		print "dir: "  +screen.current_graphs_dir
		#self.model_editor.current_graphs_file = the_file.split("/")[-1]
		#self.model_editor.current_graphs_dir = "/".join(the_file.split("/")[:-1])+"/"
		
		load_structure = {}
		
		if self.isEmpty(the_file):
			return
			
		print "Loading graphs file ["+the_file+"]"
		try:
			with open(the_file) as data_file:
				load_structure = json.load(data_file)
		except Exception:
			print "Error! Could not load the graphs json data file["+str(the_file)+"] - It either doesn't exist or is malformed."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the graphs json data file["+str(the_file)+"] - It either doesn't exist or is malformed."
			alert.open()
			return
			
		graph_objs = load_structure.get('data')
		if(graph_objs == None):
			print "Error! Could not load the parameter sweep json data file["+str(the_file)+"] - It either doesn't exist or is malformed."
			return
			
		self.the_graph_objects = {}
		try:
			for obj in graph_objs:
				_graph_id = obj["_graph_id"]
				_graph_type = obj["_graph_type"]
				_graph_type = obj["_graph_type"]
				_target = obj["_target"]
				_file = obj["_file"]
				_path = obj["_path"]
				_x_id = obj["_x_id"]
				_y_ids = obj["_y_ids"]
				new_obj = GraphObject(_graph_id, _graph_type, _target, _file, _path, _x_id, _y_ids)
				self.the_graph_objects[_graph_id] = new_obj
		except Exception:
			print "Error! Could not load the graphs json data file["+str(the_file)+"] - The file is malformed (its contents do not describe graph objects)."
			alert = AlertPopup()
			alert.the_text.text = "Could not load the graphs json data file["+str(the_file)+"] - The file is malformed (its contents do not describe graph objects)."
			alert.open()
			return
		
    def saveCurrentGraphs(self, workbench_id=None, overwrite=False):
		self.saveGraphs(self.current_graphs_file, "", workbench_id, overwrite)
			
    def saveGraphsFile(self, popup):
		file_name = popup.file_name.text
		file_path = popup.file_name2.text
		self.saveGraphs(file_name, file_path)
		popup.dismiss()
		
    def saveGraphs(self, file_name, file_path, workbench_id=None, overwrite=False, popup=None):
		if popup:
			popup.dismiss()
			
		if file_name.startswith("/") or file_name.startswith("."):
			the_file = file_name
		else:
			the_file = file_path + file_name
		
		if self.isEmpty(the_file.split("/")[-1]):
			return
			
		if len(the_file) == 0:
			cancel = True
			if workbench_id:
				if len(self.the_graph_objects) > 0:
					the_file = "my_simbiotics/graphs/"+workbench_id.replace(".json","")+"_graphs.json"
					cancel = False
			if cancel:
				return
			
		if not the_file.endswith(".json"):
			the_file = the_file+".json"
		
		if the_file.replace(".json","").isspace():
			return
			
		if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Graphs file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
				
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.saveGraphs(file_name, file_path, None, True, popup), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid.add_widget(button)
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
			
		self.current_graphs_file = the_file
		self.model_editor.current_graphs_file = the_file.split("/")[-1]
		self.model_editor.current_graphs_dir = "/".join(the_file.split("/")[:-1])+"/"
		
		
		graph_data = self.generateSaveData()	
		save_structure = {}
		save_structure['id'] = the_file
		save_structure['data'] = graph_data
		
		self.saveGraphsFileAs(self.model_editor.current_graphs_file, self.model_editor.current_graphs_dir, save_structure)
     
    def generateSaveData(self):
		graph_data = []
		for graph_id, graph_obj in self.the_graph_objects.iteritems():
			graph_obj_data = {}
			for attr, value in graph_obj.__dict__.iteritems():
				graph_obj_data[attr] = value
			graph_data.append(graph_obj_data)     
		return graph_data  
			   
    def saveGraphsFileAs(self, graphs_file, graphs_dir, save_structure=None):
		the_file = graphs_dir + graphs_file
		if not save_structure:
			graph_data = self.generateSaveData()
			save_structure = {}
			save_structure['id'] = the_file
			save_structure['data'] = graph_data
		self.model_editor.current_graphs_file = graphs_file
		self.model_editor.current_graphs_dir = graphs_dir
		self.current_graphs_file = graphs_dir + graphs_file
		
		if qUtility.isFileNameEmpty(the_file):
			print "Bad file name ["+str(the_file)+"]"
			return
		
		try:
			with open(the_file, 'w') as outfile:
				json.dump(save_structure, outfile)
				print "Saved graphs to ["+str(the_file)+"]"
		except:
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "There was an error saving the graphs file as [ "+str(the_file)+" ] doesn't exist"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
			
				
    def getGraphsString(self):
		return ",".join(self.the_graph_objects.keys())
		
    def getAttachedGraphsString(self):
		return ",".join(self.attached_graph_objects)
	   
    def isEmpty(self, string):
		return (len(string.replace(".json","").replace(" ","")) == 0) or (string.replace(".json","").replace(" ","").isspace())
			
    def generateFullPath(self):
		if self.isEmpty(self.current_graphs_file):
			return ""
		if self.current_graphs_file == self.model_editor.current_graphs_dir:
			return ""
		return self.current_graphs_file

    def generateFileName(self):
		return self.current_graphs_file.split("/")[len(self.current_graphs_file.split("/"))-1]
		
