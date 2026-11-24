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

from ast import literal_eval
import subprocess
import time
import random
import os
import json
import glob
import copy
from ParameterSweepObject import ParameterSweepObject

global simbiotics_library_file

import qEasybiotics

simbiotics_library_file = qEasybiotics.simbiotics_library_file

class qConfigManager(object):
	
    def __init__(self, model_editor):
		self.model_editor = model_editor 
          
		
    def createNewConfig(self, popup=None, overwrite=False):
		the_config_file = popup.the_text2.text
		the_config_dir = popup.the_text.text
		
		if not the_config_file.endswith(".json"):
			the_config_file = the_config_file+".json"

		self.newConfig(the_config_file, the_config_dir, False, popup)
		#self.model_editor.generateNewConfig(the_config_file, the_config_dir)
		#if popup:
		#	popup.dismiss()
	
    def newConfig(self, the_config_file, the_config_dir, overwrite=False, popup=None):
        if popup:
			popup.dismiss()
		
        the_file = self.model_editor.config_dir+the_config_file
        
        if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Config file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
					
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="Yes", font_size=fontsize, on_press=lambda a: self.newConfig(the_config_file, the_config_dir, True, popup), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.dismiss(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return

        
        self.model_editor.generateNewConfig(the_config_file, the_config_dir)
        self.saveConfig(True, None, "config_template.json")
			
    def loadConfig(self, popup=None):
		the_config_file = popup.the_text.text
		the_config_dir = popup.the_text2.text
		self.loadConfigFile(the_config_file, the_config_dir)
		if popup:
			popup.dismiss()
			
    def loadConfigFile(self, the_config_file, the_config_dir):
		if not the_config_file.endswith(".json"):
			the_config_file += ".json"
		
		the_file = the_config_dir+the_config_file

		if not os.path.exists(the_file):
        
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "The file [ "+str(the_file)+" ] doesn't exist"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
			return False
			
		self.model_editor.generateAndRenderConfig(the_config_file, the_config_file, the_config_dir, the_config_dir)
		self.model_editor.generateMasterTree()
		
    def saveConfigFile(self, popup):
        old_name = self.model_editor.config_file
        config_file = popup.file_name.text
        config_dir = popup.file_name2.text
        self.model_editor.config_file = config_file.encode("utf-8")
        self.model_editor.config_dir = config_dir.encode("utf-8")
        
        if not self.model_editor.config_file.endswith(".json"):
			self.model_editor.config_file += ".json"
			
        self.saveConfig(False, None, old_name)
        popup.dismiss()
        				
    def saveConfig(self, overwrite=False, popup=None, old_name=None, config_tree_cut=None):
			
        if not self.model_editor.master_tree:
			data = {}
			#qEventManager.postEvent(Event("no_tree", "notification", "no_run", data))
			self.model_editor.last_action = "No config to save"
			self.model_editor.displayInfo()
			return
			
        if popup:
			popup.dismiss()
			
        if not self.model_editor.config_file.endswith(".json"):
			self.model_editor.config_file = self.model_editor.config_file + ".json"
			
        the_file = self.model_editor.config_dir+self.model_editor.config_file
        for key, value in self.model_editor.edited.iteritems() :
            self.model_editor.tree_manager.updateEntry(key, value)
        self.edited = {}

        if old_name:
			config_data = self.model_editor.tree_manager.getEntryData(old_name)
        else:		
			config_data = self.model_editor.tree_manager.getEntryData(self.model_editor.config_file)

        if not config_tree_cut:
			config_tree_cut = {}

			for config_item in config_data:
				the_id = config_item.get('id')
				the_data = config_item.get('data')
				config_tree_cut[the_id] = the_data
				
				
			
        if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Config file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
				
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.saveConfig(True, popup, None, config_tree_cut), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid.add_widget(button)
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
			
        self.saveConfigFileAs(self.model_editor.config_file, self.model_editor.config_dir, config_tree_cut)
        
        self.model_editor.last_action = "Saved config [ "+the_file+" ]"
        self.model_editor.displayInfo()
        self.loadConfigFile(self.model_editor.config_file, self.model_editor.config_dir)
   
    def saveConfigFileAs(self, config_file, config_dir, config_tree_cut=None):
			
		if not config_tree_cut:
			config_data = self.model_editor.tree_manager.getEntryData(self.model_editor.config_file)
			config_tree_cut = {}
			for config_item in config_data:
				the_id = config_item.get('id')
				the_data = config_item.get('data')
				config_tree_cut[the_id] = the_data
				
		self.model_editor.config_file = config_file
		self.model_editor.config_dir = config_dir
		the_file = config_dir + config_file
		
		if qUtility.isFileNameEmpty(the_file):
			print "Bad file name ["+str(the_file)+"]"
			return
			
		try:
			with open(the_file, 'w') as outfile:
				json.dump(config_tree_cut, outfile)
				print "Saved config to ["+str(the_file)+"]"
		except:
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "There was an error saving the configuration file as [ "+str(the_file)+" ] doesn't exist"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
	   
    def generateFullPath(self):
		return self.model_editor.config_dir+self.model_editor.config_file
		 		
