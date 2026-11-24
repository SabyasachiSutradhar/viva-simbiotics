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
from kivy.uix.splitter import Splitter
from kivy.graphics import *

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
import qEventManager
import qWizard
from qWizard import *
from threading import Thread
from time import sleep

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

class GraphicalEditScreen(Screen):
	initialised = False
	the_canvas = None
	the_float = None
	the_display = None
	display_grid = None
	splitter = None
	load_graphics_functions = {}
	current_widget = None
	widget_touched = False
	
	lines = []
	model_widgets = {}
	interactions = []
	
	def __init__(self, *args, **kwargs):
		super(Screen, self).__init__(*args, **kwargs)
		self.loadGraphicsFunctions()
		
		

	#####################################################################
	#######				LOADING									  #######
	#####################################################################
	
	def loadGraphicsFunctions(self):
		self.load_graphics_functions["world"] = self.loadWorld
		self.load_graphics_functions["species"] = self.loadCell
		self.load_graphics_functions["chemicals"] = self.loadModelWidget
		self.load_graphics_functions["interactions"] = self.bufferInteraction
		self.load_graphics_functions["exporters"] = self.loadExporters
		self.load_graphics_functions["initial_conditions"] = self.loadExperiments
		
	number_of_cells = 0
	def loadModelGraphically(self, model_tree, model_tree_obj):
		for id, model_widget in self.model_widgets.iteritems():
			self.removeModelWidget(id, model_widget)
		self.number_of_cells = 0
		self.model_widgets = {}
		thread = Thread(target = self.populate, args = (model_tree, model_tree_obj, ))
		thread.start()
		#thread.join()
		
		
	def populate(self, model_tree, model_tree_obj):
		for node in model_tree_obj.iterate_all_nodes():
			if not hasattr(node, "path"):
				continue
			self.loadNodeGraphically(node, model_tree, model_tree_obj)
		
		sleep(1)
		self.generateInteractions()
			
		
	@mainthread	
	def loadNodeGraphically(self, node, model_tree, model_tree_obj):
		the_key = node.path + node.text
			
		data = qUtility.getModelEditorScreen().tree_manager.getEntryFrom(the_key, model_tree)
			
		split_path = node.path.split("/")
		if len(split_path) > 1:
			func = self.load_graphics_functions.get(split_path[-2])
			if func:
				func(split_path[-2], node, data)
				
	@mainthread
	def initialise(self):
		if self.initialised:
			return
		self.initialised = True
		grid = self.canvas_grid
		self.the_canvas = StaticCanvas(pos_hint={'top':0.97, 'right':1}, size_hint=(1, 1))
		self.the_float = FloatCanvas(pos_hint={'top':0.97, 'right':1}, size_hint=(1, 1))
		self.the_display = DisplayPanel(pos_hint_x= 0.5, size_hint=(1, 1))
		
		self.splitter = Splitter(sizable_from = 'right', size_hint=(0.6, 1))
		self.splitter.add_widget(self.the_canvas)
		self.splitter.min_size = self.width/2
		self.splitter.max_size = self.width
		
		grid.add_widget(self.the_display)
		grid.add_widget(self.splitter)
		
	
	@mainthread
	def removeModelWidget(self, id, widget):
		self.the_canvas.remove_widget(widget)
		
	@mainthread
	def addModelWidget(self, widget):
		the_id = widget.data.get('id')
		self.model_widgets[the_id] = widget
		print "ADDED WIDGET: " + str(the_id) + " -> " + str(widget)
		self.the_canvas.add_widget(widget)
		
		print "NUM OF WIDGETS ISL : " + str(len(self.the_canvas.children))
		print "NUM OF LINES ISL : " + str(len(self.lines))
		
	@mainthread
	def addFloatingWidget(self, widget):
		the_id = widget.data.get('id')
		self.model_widgets[the_id] = widget
		print "ADDED FLOATING WIDGET: " + str(the_id) + " -> " + str(widget)
		self.the_float.add_widget(widget)
		
	def loadModelWidget(self, target, node, data):
		x = 350 * self.number_of_cells
		cell_widget = ModelWidget(pos_hint_x=None, pos_hint_y=None, pos=(600, x), source=qUtility.getModelEditorScreen().image_manager.getWidgetImage(target))
		cell_widget.size_hint = (None, None)
		cell_widget.size = (200, 200)
		self.number_of_cells = self.number_of_cells + 1
		cell_widget.target = target
		cell_widget.data = data
		self.addModelWidget(cell_widget)
		
	def loadCell(self, target, node, data):
		x = 350 * self.number_of_cells
		cell_widget = ModelWidget(pos_hint_x=None, pos_hint_y=None, pos=(600, x), source=qUtility.getModelEditorScreen().image_manager.getWidgetImage("cell_bacillus"))
		cell_widget.size_hint = (None, None)
		cell_widget.size = (200, 200)
		self.number_of_cells = self.number_of_cells + 1
		cell_widget.target = "cell_bacillus"
		cell_widget.data = data
		self.addModelWidget(cell_widget)
		
	def loadWorld(self, target, node, data):
		x = 350 * self.number_of_cells
		#cell_widget = Draggable(psource=qUtility.getModelEditorScreen().image_manager.getImage("default"))
		world_widget = ModelWidget(pos_hint_x=None, pos_hint_y=None, pos=(200, x), source=qUtility.getModelEditorScreen().image_manager.getWidgetImage("3d_world"))
		world_widget.size_hint = (None, None)
		world_widget.size = (500, 500)
		world_widget.target = "3d_world"
		world_widget.data = data
		self.addModelWidget(world_widget)
		
	def loadExporters(self, target, node, data):
		x = 350 * (self.number_of_cells+1)
		y = 400
		#cell_widget = Draggable(psource=qUtility.getModelEditorScreen().image_manager.getImage("default"))
		world_widget = ModelWidget(pos_hint_x=None, pos_hint_y=None, pos=(y, x), source=qUtility.getModelEditorScreen().image_manager.getWidgetImage("exporters"))
		world_widget.size_hint = (None, None)
		world_widget.size = (300, 300)
		world_widget.target = "exporters"
		world_widget.data = data
		self.addModelWidget(world_widget)
		
	def loadExperiments(self, target, node, data):
		x = 350 * (self.number_of_cells+1)
		y = 800
		#cell_widget = Draggable(psource=qUtility.getModelEditorScreen().image_manager.getImage("default"))
		world_widget = ModelWidget(pos_hint_x=None, pos_hint_y=None, pos=(y, x), source=qUtility.getModelEditorScreen().image_manager.getWidgetImage("experiments"))
		world_widget.size_hint = (None, None)
		world_widget.size = (300, 300)
		world_widget.target = "experiments"
		world_widget.data = data
		self.addModelWidget(world_widget)

	#####################################################################
	#######				INTERACTIONS							  #######
	#####################################################################	
				
	def generateAllLinesForPairs(self, interaction_pairs, data):
		lines = []
		print "TRYING TO GENERATE LINES: " + str(interaction_pairs)
		for id1, id2 in interaction_pairs:
			for species1 in id1:
				for species2 in id2:
					print species1.get('id')+"\tspecies1: " + str(species1)
					print species2.get('id')+"\tspecies2: " + str(species2)
					for key, wid in self.model_widgets.iteritems():
						print "KEY: " + str(key)+"\tIWDGET: " + str(wid)
						
					wid1 = self.model_widgets.get(species1.get('id'))
					wid2 = self.model_widgets.get(species2.get('id'))
	
					line = InteractionLine()
					line.pos_hint_x = None
					line.pos_hint_y = None
					line.partner_a = wid1
					line.partner_b = wid2
					x1 = wid1.x + (wid1.width/2)
					y1 = wid1.y + (wid1.height/2)
					x2 = wid2.x + (wid2.width/2)
					y2 = wid2.y + (wid2.height/2)
					
					wid1.addInteractionAsA(line)
					wid2.addInteractionAsB(line)
					
					print "WID1: " + str(wid1) + "\tTARGET: " + str(wid1.target)
					print "WID2: " + str(wid2) + "\tTARGET: " + str(wid2.target)
					line.the_position = [x1, y1, x2, y2]
					line.target = "interactions"
					line.data = data
					lines.append(line)
					
					self.lines.append(line)
		return lines
		
		
	def removeAllLines(self):
		for line in self.lines:
			self.removeLine(line)
			
	def removeLine(self, line):
		self.removeModelWidget(line.data.get('id'), line)
			
	def drawAllInteractionLines(self, lines):
		for line in lines:
			print "LINE: " +str(line)
			self.addModelWidget(line)
		
	def bufferInteraction(self, target, node, data):	
		self.interactions.append(data)
	
	def generateInteractions(self):
		for interaction_data in self.interactions:
			interaction_pairs = self.getAllPairsForInteraction(interaction_data)
			lines = self.generateAllLinesForPairs(interaction_pairs, interaction_data)
			self.drawAllInteractionLines(lines)
		
	def getAllPairsForInteraction(self, data):
		return self.getAllPairsFrom(self.getAllInteractees(data))

	def getAllInteractees(self, data):
		partner_as = []
		partner_bs = []
		for item in data.get('data'):
			if item.get('id') == "partner_a":
				target_id = item.get('data')
				partner_as.append(self.resolveCellsWithAdhesin(target_id))
			if item.get('id') == "partner_b":
				target_id = item.get('data')
				partner_bs.append(self.resolveCellsWithAdhesin(target_id))
		return partner_as, partner_bs
		
	def getAllPairsFrom(self, all_as_and_bs):
		pairs = []
		all_as = all_as_and_bs[0]
		all_bs = all_as_and_bs[1]
		
		for a in all_as:
			for b in all_bs:
				if self.doesntExistIn(a, b, pairs):
					pairs.append((a, b))
		return pairs
	
	def doesntExistIn(self, a, b, list):
		return not ((a, b) in list or (b, a) in list)
	
	def resolveCellsWithAdhesin(self, target_id):
		model_editor = qUtility.getModelEditorScreen()
		all_species = model_editor.tree_manager.getEntryDataFrom("species", model_editor.model_tree)
		species_list = []
		behaviours_to_check = []
		for species in all_species:
			for some_data in species.get('data'):
				if some_data.get('id') == "the_behaviours":
					for behaviour in some_data.get('data'):
						behaviours_to_check.append((species, behaviour))
						
		for (species, behaviour) in behaviours_to_check:
			if self.hasAdhesin(behaviour, target_id):
				if species not in species_list:
					species_list.append(species)
		return species_list
		
	def hasAdhesin(self, behaviour, target_id):
		model_editor = qUtility.getModelEditorScreen()
		all_behaviours = model_editor.tree_manager.getEntryDataFrom("behaviours", model_editor.model_tree)
			
		for a_behaviour in all_behaviours:
			if a_behaviour.get('id') == behaviour.get('id'):
				for a_property in a_behaviour.get('data'):
					if a_property.get('id') == "sites":
						for site in a_property.get('data'):
							for site_data in site.get('data'):
								if site_data.get('data') == target_id:
									return True
		return False
		
		
		
	#####################################################################
	#######				DISPLAY									  #######
	#####################################################################		
		
	def clearDisplayPanel(self):
		self.the_display.remove_widget(self.display_grid)
		
	def updateDisplayPanel(self, widget=None):
		if not widget:
			widget = self.current_widget
		
		self.clearDisplayPanel()
		
		data = widget.data
		target = widget.target
		
		self.display_grid = GridLayout(pos_hint_x=None, pos_hint_y=None, pos=((self.width * 0.7)+100, self.height * 0.8))
		self.display_grid.cols = 2
		self.display_grid.add_widget(Label(text=target))
		if hasattr(widget, "interactions"):
			self.display_grid.add_widget(Label(text=str(widget.interactions), pos_hint_y=2))
		self.the_display.add_widget(self.display_grid)
		
	def on_touch_down(self, touch):
		self.widget_touched = False
		super(GraphicalEditScreen, self).on_touch_down(touch)
		print self.widget_touched
		if not self.widget_touched:
			self.deselectWidgets()

			
	def selectWidget(self, widget):
		if widget.is_grabbed:
			return
		if self.current_widget and not widget == self.current_widget:
			self.current_widget.source = qUtility.getModelEditorScreen().image_manager.getWidgetImage(self.current_widget.target)
			self.current_widget.is_selected = False		
		widget.source = qUtility.getModelEditorScreen().image_manager.getWidgetImage(widget.target, "selected")
		self.current_widget = widget
		self.current_widget.is_selected = True
		self.updateDisplayPanel(widget)
		
	def grabWidget(self, widget):
		if self.current_widget and not widget == self.current_widget:
			self.current_widget.source = qUtility.getModelEditorScreen().image_manager.getWidgetImage(self.current_widget.target)
			self.current_widget.is_grabbed = False
			self.current_widget.is_selected = False
		widget.source = qUtility.getModelEditorScreen().image_manager.getWidgetImage(widget.target, "grabbed")
		self.current_widget = widget
		
	def releaseWidget(self, widget):
		widget.source = qUtility.getModelEditorScreen().image_manager.getWidgetImage(widget.target)
		widget.is_grabbed = False
		widget.is_selected = False
		self.current_widget = None
		
	def deselectWidgets(self):
		if not self.current_widget:
			return
		self.current_widget.source = qUtility.getModelEditorScreen().image_manager.getWidgetImage(self.current_widget.target)
		self.current_widget.is_selected = False	
		self.current_widget.is_grabbed = False	
		self.current_widget = None
		
