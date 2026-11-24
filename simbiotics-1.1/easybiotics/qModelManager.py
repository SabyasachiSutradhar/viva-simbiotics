import matplotlib.pyplot as plt
import matplotlib.animation as animation
import subprocess
import os
import os.path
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

class qModelManager(object):
	
    def __init__(self, model_editor):
		self.model_editor = model_editor 
   
	
	
	######################################################
	########		MODEL 					##############
	######################################################
	   
    def newModel(self, popup):
        new_model_id = popup.the_text2.text
        the_model_dir = popup.the_text.text
        self.createNewModel(new_model_id, the_model_dir)
        popup.dismiss()

		
    def createNewModel(self, new_model_id, the_model_dir, overwrite=False, popup=None):
        if popup:
			popup.dismiss()
			
        the_file = the_model_dir + new_model_id
        
        if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Model file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
					
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				button = Button(text="Yes", font_size=fontsize, on_press=lambda a: self.createNewModel(new_model_id, the_model_dir, True, popup), background_color=[0.6, 0.58, 0.65, 0.75])
				self.model_editor.yes_selection = button
				inner_grid.add_widget(button)
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.cancel(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
					
        if not os.path.isdir(the_model_dir):
			alert = AlertPopup()
			alert.open()
			alert.the_text.text = "Could not create/save model as the directory ["+the_model_dir+"] does not exist"
			alert.the_text.font_size = App.get_running_app().fontsize("subheading_font_size")
			print "...Error! Could not create/save model as the directory ["+the_model_dir+"] does not exist"
			return
		
        self.model_editor.model_dir = the_model_dir	
       	
        model_dir = "examples/models/"
			
        if new_model_id.startswith("/"):
			tokens = new_model_id.split("/")
			model_dir = ""
			for i in range(len(tokens)-1):
				model_dir += tokens[i]+"/"
			new_model_id = tokens[len(tokens)-1]
					
        if not new_model_id.endswith(".json"):
			new_model_id = new_model_id+".json"
			
        self.model_editor.generateNewModel(new_model_id, the_model_dir)
        self.saveModel(True)
        
	
	
	######################################################
	########		LOADING 				##############
	######################################################
		
    def loadModel(self, popup=None):
		if popup:
			if hasattr(popup, "the_dir"):
				self.model_editor.model_dir = popup.the_dir.text
			if hasattr(popup, "the_text"):
				the_text = popup.the_text.text
				if the_text.startswith("/"):
					tokens = the_text.split("/")
					self.model_editor.model_dir = ""
					for i in range(len(tokens)-1):
						self.model_editor.model_dir += tokens[i]+"/"
					self.model_editor.model_file = tokens[len(tokens)-1]
				else:
					self.model_editor.model_file = popup.the_text.text
		if self.loadModelFile():
			self.model_editor.generateNewConfigIfNotThere()

    def loadModelFile(self, model_file=None, model_dir=None):
		if not model_dir:
			model_dir = self.model_editor.model_dir
		if not model_file:
			model_file = self.model_editor.model_file
			
		if not model_file.endswith(".json"):
			model_file = model_file+".json"		
			
		print "\n\n== [ Easybiotics "+App.get_running_app().getSimbioticsVersion()+" ] =="
		print "...loading model\nModel directory: " + model_dir +"\nModel file: " + model_file+"\n\n"
		
		self.model_editor.closePopup()
		
		## if loading an example, ensure the model directory is the default directory (pointing to the examples) 
		is_example_model = self.isExampleModel(self.model_editor.model_file, model_dir)
		if is_example_model:
			tmp = model_dir
			model_dir = self.model_editor.examples_dir
		
		the_file = model_dir+model_file

		if not os.path.exists(the_file):
        
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "The file [ "+str(the_file)+" ] doesn't exist"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
			return False
			
		self.model_editor.generateAndRenderModel(model_file, model_file, model_dir, model_dir)
		self.model_editor.generateNewConfigIfNotThere()
		self.model_editor.generateMasterTree()
		self.model_editor.ensureScreen()
		
		## if loading an example, set the model directory back to the user directory (so not to overwrite the examples)
		if is_example_model:
			self.model_editor.model_dir = tmp
			
			## display popup to inform user must save under a different file name if they wish to save their modifications
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "You've loaded an example model - if you wish to keep your changes please save the model under a different file name"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
			
			#save the new model
			self.saveModel(True)

	######################################################
	########		SAVING 					##############
	######################################################
			
    def saveModel(self, overwrite=False):
        for key, value in self.model_editor.edited.iteritems() :
            self.model_editor.tree_manager.updateEntry(key, value)
		
        if not self.model_editor.model_file.endswith(".json"):
			self.model_editor.model_file += ".json"
			
        self.saveModelCurrentState(overwrite)
        self.model_editor.edited = {}			
		
    def saveModelFile(self, popup, close_popup=True):
        self.model_editor.model_dir = popup.directory.text
        self.model_editor.model_dir = self.model_editor.model_dir.encode("utf-8")
        self.model_editor.model_file = popup.file_name.text
        self.model_editor.model_file = self.model_editor.model_file.encode("utf-8")
        
        if not self.model_editor.model_file.endswith(".json"):
			self.model_editor.model_file += ".json"
        
        self.saveModelCurrentState()
        if close_popup:
			if popup:
				popup.dismiss()
   
   
    def saveModelCurrentState(self, overwrite=False, popup=None):
		
        if not self.model_editor.master_tree:
			data = {}
			#qEventManager.postEvent(Event("no_tree", "notification", "no_run", data))
			self.model_editor.last_action = "No model to save"
			self.model_editor.displayInfo()
			return
			
        if popup:
			popup.dismiss()
			
			
        if not self.model_editor.model_file.endswith(".json"):
			self.model_editor.model_file = self.model_editor.model_file + ".json"
			
        the_file = self.model_editor.model_dir+self.model_editor.model_file
        if not overwrite:
			if os.path.exists(the_file):
				app = App.get_running_app()
				fontsize = app.fontsize("subheading_font_size")
				popup = EmptyGridPopup()
				popup.grid.cols = 1
				popup.size_hint = (0.7, 0.2)
				popup.grid.add_widget(Label(text="Model file [ "+the_file+" ] already exists, do you want to overwrite it?", font_size=fontsize))
				
				inner_grid = GridLayout()
				inner_grid.cols = 5
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="Yes", font_size=fontsize, on_press=lambda a: self.saveModelCurrentState(True, popup), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				inner_grid.add_widget(Button(text="No", font_size=fontsize, on_press=lambda a: popup.dismiss(), background_color=[0.6, 0.58, 0.65, 0.75]))
				inner_grid.add_widget(TransparentLabel())
				popup.grid.add_widget(inner_grid)
				popup.grid.add_widget(TransparentLabel())
				popup.open()
				return
			
				
        self.saveModelFileAs(self.model_editor.model_file, self.model_editor.model_dir)
        self.model_editor.last_action = "Saved model [ "+the_file+" ]"
        self.model_editor.displayInfo()
        
        if isinstance(self.model_editor.model_tree, bool):
			print "ModelManager.saveModelCurrentState() Error ! The model tree is malformed"
			return
        self.model_editor.model_tree["id"] = self.model_editor.model_file
        self.model_editor.renderModel()

    def generateFullPath(self):
		return self.model_editor.model_dir+self.model_editor.model_file
		 		
    def saveModelFileAs(self, model_file, model_dir, store_names=True):
		if not store_names:
			original_file = self.model_editor.model_file
			original_dir = self.model_editor.model_dir
			
		self.model_editor.model_file = model_file 
		self.model_editor.model_dir = model_dir 
			
		file_name = model_dir + model_file
		print "Saved model to [" + file_name + "]"
		
		if qUtility.isFileNameEmpty(file_name):
			print "Bad file name ["+str(file_name)+"]"
			return
			
		if file_name == "/.json":
			print "Bad file name ["+str(file_name)+"]"
			return
			
		try:
			with open(file_name, 'w') as outfile:
				json.dump(self.model_editor.model_tree, outfile)
		except:
			popup = AlertPopup()
			popup.size_hint = (0.75, 0.15)
			popup.title = "Notification"
			popup.the_text.text = "There was an error saving the model file as [ "+str(the_file)+" ] doesn't exist"
			popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
			popup.open()
		
		if not store_names:
			self.model_editor.model_file = original_file
			self.model_editor.model_dir = original_dir
		
    def isExampleModel(self, model_file, model_dir):
		return (model_file in self.getListOfExampleModels()) and (model_dir == self.model_editor.examples_dir)
	
    def getListOfExampleModels(self):
        if self.model_editor.example_models:
			return self.model_editor.example_models
			
        self.model_editor.example_models = []
		
        with open(simbiotics_library_file) as data_file:
            the_tree = json.load(data_file)
        
        the_tree = self.model_editor.tree_manager.getEntryFrom("example_models", the_tree)
        
        items = the_tree.get("data")
        for item in items:
			example_id = item.get("id").encode("utf-8")
			java_model = item.get("data").encode("utf-8")
			self.model_editor.example_models.append(example_id)
			
        self.model_editor.example_models.append("tut4_triggers.json")
			
        if not the_tree:
            self.closePopup()
            self.open_popup("custom_"+str(key))
            print "Could not load JSON tree... so opening a custom popup for key [custom_"+str(key)+"]"
            return []
        return self.model_editor.example_models
