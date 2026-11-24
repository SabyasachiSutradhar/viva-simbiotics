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

class qPopupManager(object):
	
    def __init__(self, model_editor):
		self.model_editor = model_editor 
   
    def on_checkbox_active(self, checkbox, value):
		target = checkbox.target

		print "Set save changes to apply to ["+str(target)+"] = " + str(value)
		self.model_editor.save_targets[target] = value
		
		if target == "check_overwrite":
			return
			
		if target == "bench":
			if value:
				for a_target, active in self.model_editor.save_targets.iteritems():
					if a_target == "bench" or a_target == "check_overwrite":
						continue
					active = True
					self.model_editor.checkboxes.get(a_target).active = True
		else:
			if not value:
				self.model_editor.save_targets["bench"] = False
				self.model_editor.checkboxes.get("bench").active = False
    
    def create_checkbox(self, target):
		checkbox = MyCheckBox()
		checkbox.target = target
		checkbox.active = self.model_editor.save_targets.get(target)
		checkbox.bind(active=self.on_checkbox_active)
		self.model_editor.checkboxes[target] = checkbox
		return checkbox		
	
    def createLabel(self, text, colour):
		app = App.get_running_app()
		fontsize = app.fontsize("label_font_size")
		l = Label(text=text, color=colour, markup=True, font_size=fontsize)
		return l
		
    def colourIfFileExists(self, text_input, file, check_dir=False, directory=None):
		text_input.value = file
		
		if directory:
			file = directory + file
			
		if check_dir:
			path = "/".join(file.split("/")[:-1])
			
			if not os.path.isdir(path):
				text_input.background_color = [1.0, 0.8, 0.8, 1.0]
				return
		
		if not file.endswith(".json"):
			file = file + ".json"
		if os.path.isfile(file):
			text_input.background_color = [0.8, 0.8, 1.0, 1.0]
		else:
			text_input.background_color = [0.8, 1.0, 0.8, 1.0]
			
		
	
    def colourIfDirExists(self, text_input, file):
		text_input.value = file
		if not os.path.isdir(file) or not file.endswith("/"):
			text_input.background_color = [1.0, 0.8, 0.8, 1.0]
		else:
			text_input.background_color = [0.8, 1.0, 0.8, 1.0]
				 
    def open_popup(self, the_target, info=None, old_popup=None):
        if old_popup:
			old_popup.dismiss()
			
        app = App.get_running_app()
				
        if(the_target == "Search"):
			info = the_target
			the_target = "filebar_search"

        if(the_target == "load_menu"):
			the_popup = EmptyGridPopup()
			the_popup.open()
			the_popup.title = "New"
			the_popup.size_hint = (0.5, 0.5)
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Button(text="Load project", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("load_workbench", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="Load config", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("load_config", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="Load model", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("edit_model", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="Load graphs", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("load_graphs", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="Load parameter sweeps", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("load_parameter_sweep", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			return            	
        if(the_target == "new_menu"):
			the_popup = EmptyGridPopup()
			the_popup.open()
			the_popup.title = "New"
			the_popup.size_hint = (0.5, 0.5)
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Button(text="New project", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("new_workbench", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="New config", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("new_config", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="New model", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("new_model", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="New graphs", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("new_graphs", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="New parameter sweeps", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("new_parameter_sweep", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			return         	
        if(the_target == "edit_menu"):
			the_popup = EmptyGridPopup()
			the_popup.open()
			the_popup.title = "New"
			the_popup.size_hint = (0.5, 0.2)
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Button(text="Edit/create graph objects", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("edit_graphs", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.grid.add_widget(Button(text="Edit/create parameter sweep objects", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.open_popup("edit_parameter_sweep", None, the_popup), background_color=[0.65, 0.65, 0.8, 0.8]))
			return
            
        if(the_target == "tutorial"):
			the_popup = EmptyGridPopup()
			the_popup.open()
			full_path = info
			the_popup.target = full_path
			tree = CustomTreeView()
			tree.root_options = { 'text': 'Double-click on a walkthrough to load it', 'font_size': app.fontsize("tree_parent_font_size"), 'color': app.config_parent_colour}
			tree.hide_root = False
			tree.indent_level = app.indent_level
			tree.size_hint_y = None
			tree.height = app.root.get_screen("model_edit").height
			
			scroll_view = ScrollView()
			scroll_view.add_widget(tree)
			the_popup.grid.add_widget(scroll_view)
			self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], tree, "walkthroughs", "load_walkthrough_button", 1)
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "run_walkthrough"):
			self.model_editor.wizard.runWalkthrough(info.get('walkthrough_id'))
        if(the_target == "controls_shortcuts"):
			the_popup = EmptyGridPopup()
			the_popup.size_hint = (None, None)
			the_popup.width = 800
			the_popup.height = 700
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Label(text="Keyboard shotcuts: ", size_hint_y=None, height=150, font_size=app.fontsize("heading_font_size")))
			inner_grid = GridLayout()
			inner_grid.cols = 2
			
			fontsize = app.fontsize("label_font_size")
			color1 = [0.65, 0.7, 0.65, 0.95]
			color2 = [0.65, 0.75, 0.7, 0.95]
			color3 = [0.7, 0.7, 0.65, 0.95]
			color4 = [0.75, 0.65, 0.65, 0.95]
			inner_grid.add_widget(self.createLabel("Save changes", color1))		
			inner_grid.add_widget(self.createLabel("[b]Ctrl + S[/b]", color1))		
			inner_grid.add_widget(self.createLabel("Run", color1))
			inner_grid.add_widget(self.createLabel("[b]Ctrl + R[/b]", color1))
			inner_grid.add_widget(self.createLabel("Run w/ graphs", color1))	
			inner_grid.add_widget(self.createLabel("[b]Ctrl + Alt + R[/b]", color1))	
			inner_grid.add_widget(self.createLabel("Stop all simulations", color1))			
			inner_grid.add_widget(self.createLabel("[b]Escape[/b]", color1))			
			inner_grid.add_widget(TransparentLabel())		
			inner_grid.add_widget(TransparentLabel())		
			inner_grid.add_widget(self.createLabel("Search for a defined module", color4))		
			inner_grid.add_widget(self.createLabel("[b]Ctrl + F[/b]", color4))		
			inner_grid.add_widget(self.createLabel("Search for a new definition", color4))		
			inner_grid.add_widget(self.createLabel("[b]Ctrl + A[/b]", color4))		
			inner_grid.add_widget(TransparentLabel())		
			inner_grid.add_widget(TransparentLabel())		
			inner_grid.add_widget(self.createLabel("Copy selected module", color2))		
			inner_grid.add_widget(self.createLabel("[b]Ctrl + C[/b]", color2))		
			inner_grid.add_widget(self.createLabel("Paste the copied module", color2))	
			inner_grid.add_widget(self.createLabel("[b]Ctrl + V[/b]", color2))	
			inner_grid.add_widget(self.createLabel("Clear copied module slot", color2))				
			inner_grid.add_widget(self.createLabel("[b]Escape[/b]", color2))				
			inner_grid.add_widget(TransparentLabel())		
			inner_grid.add_widget(TransparentLabel())		
			inner_grid.add_widget(self.createLabel("Delete module", color3))		
			inner_grid.add_widget(self.createLabel("[b]Ctrl + D[/b] or [b]Delete[/b]", color3))		
			inner_grid.add_widget(self.createLabel("Delete module without check", color3))		
			inner_grid.add_widget(self.createLabel("[b]Ctrl + Alt + D[/b] or [b]Right-Shift + Delete[/b]", color3))		

			the_popup.grid.add_widget(inner_grid)
			the_popup.grid.add_widget(TransparentLabel(size_hint_y=None, height=100))
			the_popup.open()
			return	
        if(the_target == "save_changes_mode"):
			the_popup = EmptyGridPopup()
			the_popup.size_hint = (0.5, 0.4)
			the_popup.grid.cols = 1
			the_popup.grid.add_widget(Label(text="Set which items are quick-saved with the 'Save changes' button\n(and keyboard shortcut 'Ctrl + S') ", font_size=app.fontsize("heading_font_size")))
			inner_grid = GridLayout()
			inner_grid.cols = 4
			
			inner_grid.add_widget(TransparentLabel(size_hint_y=0.1))
			inner_grid.add_widget(Label(text="Save the project?", font_size=app.fontsize("label_font_size")))			
			inner_grid.add_widget(self.create_checkbox("bench"))
			inner_grid.add_widget(TransparentLabel())
		
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Label(text="Save config?", font_size=app.fontsize("label_font_size")))
			inner_grid.add_widget(self.create_checkbox("config"))
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Label(text="Save model?", font_size=app.fontsize("label_font_size")))
			inner_grid.add_widget(self.create_checkbox("model"))
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Label(text="Save graphs?", font_size=app.fontsize("label_font_size")))
			inner_grid.add_widget(self.create_checkbox("graphs"))
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Label(text="Save parameter sweeps?", font_size=app.fontsize("label_font_size")))
			inner_grid.add_widget(self.create_checkbox("sweeps"))
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(TransparentLabel())
			
			inner_grid.add_widget(TransparentLabel())
			inner_grid.add_widget(Label(text="[b]Check if overwriting existing file?[/b]", markup=True, font_size=app.fontsize("label_font_size")))
			inner_grid.add_widget(self.create_checkbox("check_overwrite"))
			inner_grid.add_widget(TransparentLabel())
			
			the_popup.grid.add_widget(inner_grid)
			the_popup.grid.add_widget(TransparentLabel(size_hint_y=0.25))
			
			
			the_popup.open()
			return
        if(the_target == "builder"):
			the_popup = BuilderPopup(info)
			the_popup.info = info
			the_popup.title = "Expression builder"
			the_popup.open()
			return
        if(the_target == "focus_graph_property_x"):
			the_popup = FocusGraphPropertyPopup("x_id", info)
			the_popup.info = info
			the_popup.title = "Property editor"
			the_popup.open()
			return
        if(the_target == "focus_graph_property_y"):
			the_popup = FocusGraphPropertyPopup("y_ids", info)
			the_popup.info = info
			the_popup.title = "Property editor"
			the_popup.open()
			return
        if(the_target == "focus_property"):
			the_popup = FocusPropertyPopup(info)
			the_popup.info = info
			the_popup.title = "Property editor"
			the_popup.open()
			return
        if(the_target == "graphs_info"):
			the_popup = AlertPopup()
			the_popup.size_hint = (0.8, 0.5)
			the_popup.title = "Editing graph objects"
			the_popup.the_text.text = "The modifiable parameters are 'y_value', 'x_values', 'y_min' and 'y_max'."
			the_popup.open()
			return
        if(the_target == "parameter_sweep_info"):
			the_popup = AlertPopup()
			the_popup.size_hint = (0.8, 0.5)
			the_popup.title = "Editing parameter sweep objects"
			the_popup.the_text.text = "The modifiable parameters are 'range' and 'interval'."
			the_popup.open()
			return
        if(the_target == "view_more_info"):
			the_popup = ViewMoreInfoPopup()
			the_popup.open()
			if not info:
				info = self.model_editor.current_id, self.model_editor.current_id
				
			if not info:
				return
			module_name = info[0]
			module_id = info[1]
			the_popup.the_title.text = module_name+" ("+module_id+")"
			the_description = self.model_editor.description_manager.getDetailed(module_id, module_name)
			if not the_description:
				the_description = "TEMPORARY"
				
			the_label = Label(size_hint_y=None, height=the_popup.height * .5, pos_hint=(None, None), pos_x=the_popup.x - 100, pos_y=the_popup.y - 100)
			the_label.text = the_description
			the_label.font_size = App.get_running_app().label_font_size
			the_popup.grid.add_widget(Image(source=self.model_editor.image_manager.getImage(module_name.replace(" ","_").lower(), module_name)))
			
			inner_grid = GridLayout()
			inner_grid.cols = 1
			inner_grid.add_widget(the_label)
			inner_grid2 = GridLayout()
			inner_grid2.cols = 5
			inner_grid2.row_force_default = False
			
			inner_grid2.add_widget(TransparentLabel(size_hint_x=None, width=40))
			
			button_grid = GridLayout()
			button_grid.cols = 1
			button_grid.row_force_default = False
			button_grid.add_widget(TransparentLabel(size_hint_x=None, width=40))
			button_grid.add_widget(Button(size_hint_x=None, width=40, text="<"))
			button_grid.add_widget(TransparentLabel(size_hint_x=None, width=40))
			inner_grid2.add_widget(button_grid)
			
			inner_grid2.add_widget(Image(source=self.model_editor.image_manager.getImage(module_name.replace(" ","_").lower(), module_name)))

			button_grid2 = GridLayout()
			button_grid2.cols = 1
			button_grid2.row_force_default = False
			button_grid2.add_widget(TransparentLabel(size_hint_x=None, width=40))
			button_grid2.add_widget(Button(size_hint_x=None, width=40, text=">"))
			button_grid2.add_widget(TransparentLabel(size_hint_x=None, width=40))
			inner_grid2.add_widget(button_grid2)
			
			inner_grid2.add_widget(TransparentLabel(size_hint_x=None, width=40))

			inner_grid.add_widget(inner_grid2)
			the_popup.grid.add_widget(inner_grid)
			return
        if(the_target == "add_sample"):
			the_popup = AddAModulePopup()
			the_popup.open()
			full_path = info
			the_popup.target = full_path
			self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree, "samples", "tree_view_button", 1)
			return		

        self.model_editor.remove_bubble()
        self.model_editor.closePopup()
        the_popup = None
        if(the_target == "save_all_changes_as"):
			popup = EmptyGridPopup()
			popup.grid.cols = 1
			popup.size_hint = (0.7, 0.6)
			popup.title = "Save as"
			popup.grid.add_widget(Label(text="Saving all changes to: ", font_size=app.fontsize("label_font_size")))
			
			inner_grid = GridLayout()
			inner_grid.cols = 2
				
			editor = self.model_editor
			inner_grid.add_widget(Label(text="[b]Project file:[/b] ", markup=True, font_size=app.fontsize("label_font_size")))
			text_input = TextInput(text=editor.workbench_dir+editor.workbench_file, font_size=app.fontsize("label_font_size"), multiline=False)
			text_input.bind(text = self.model_editor.setWorkbenchFile)
			self.colourIfFileExists(text_input, editor.workbench_dir+editor.workbench_file, True)
			inner_grid.add_widget(text_input)
			
			inner_grid.add_widget(Label(text="Model file: ", font_size=app.fontsize("label_font_size")))
			text_input = TextInput(text=editor.model_dir+editor.model_file, font_size=app.fontsize("label_font_size"), multiline=False)
			text_input.bind(text = self.model_editor.setModelFile)
			self.colourIfFileExists(text_input, editor.model_dir+editor.model_file, True)
			inner_grid.add_widget(text_input)
				
			inner_grid.add_widget(Label(text="Config file: ", font_size=app.fontsize("label_font_size")))
			text_input = TextInput(text=editor.config_dir+editor.config_file, font_size=app.fontsize("label_font_size"), multiline=False)
			text_input.bind(text = self.model_editor.setConfigFile)
			self.colourIfFileExists(text_input, editor.config_dir+editor.config_file, True)
			inner_grid.add_widget(text_input)
		
			inner_grid.add_widget(Label(text="Graphs file: ", font_size=app.fontsize("label_font_size")))
			text_input = TextInput(text=editor.graph_manager.generateFullPath(), font_size=app.fontsize("label_font_size"), multiline=False)
			text_input.bind(text = self.model_editor.setGraphsFile)
			self.colourIfFileExists(text_input, editor.graph_manager.generateFullPath(), True)
			inner_grid.add_widget(text_input)
		
			inner_grid.add_widget(Label(text="Parameter file: ", font_size=app.fontsize("label_font_size")))
			text_input = TextInput(text=editor.parameter_sweeper.generateFullPath(), font_size=app.fontsize("label_font_size"), multiline=False)
			text_input.bind(text = self.model_editor.setParameterSweepFile)
			self.colourIfFileExists(text_input, editor.parameter_sweeper.generateFullPath(), True)
			inner_grid.add_widget(text_input)
				
			inner_grid2 = GridLayout()
			inner_grid2.cols = 5
			inner_grid2.add_widget(TransparentLabel())
			yes_button = Button(text="Yes", font_size=app.fontsize("label_font_size"), on_press=lambda a: self.model_editor.workbench_manager.saveCurrentWorkbench(False, popup, "inactive"), background_color=[0.6, 0.58, 0.65, 0.75])
			self.model_editor.yes_selection = yes_button
			inner_grid2.add_widget(yes_button)
			inner_grid2.add_widget(TransparentLabel())
			inner_grid2.add_widget(Button(text="No", font_size=app.fontsize("label_font_size"), on_press=lambda a: popup.dismiss(), background_color=[0.6, 0.58, 0.65, 0.75]))
			inner_grid2.add_widget(TransparentLabel())
			popup.grid.add_widget(inner_grid)
			popup.grid.add_widget(TransparentLabel())
			popup.grid.add_widget(inner_grid2)
			popup.grid.add_widget(TransparentLabel())
			popup.open()
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "load_workbench"):
            the_popup = OpenEditModelPopup()
            the_popup.open()
            self.model_editor.current_popup = the_popup
            OpenEditModelPopup.target = the_target
            the_popup.title = "Load Project"
            the_popup.file_label.text = "Project file:"
			
            button = Button(text="load", font_size=app.fontsize("subheading_font_size"), background_color=[0.65, 0.65, 0.8, 0.8], on_press=lambda a: self.model_editor.loadExampleBench(the_popup))
            self.model_editor.yes_selection = button
            the_popup.inner_grid.add_widget(button)
            
            the_popup.the_text.text = "biofilm_colonisation"
            the_popup.the_dir.text = self.model_editor.workbench_dir
            self.generateAllFileBarButtonsFor(the_popup, the_target, info)
            self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree, "example_benches", "load_example_bench_button", 1)
            OpenEditModelPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "save_workbench"):
			the_popup = SaveGeneralPopup()
			the_popup.size_hint = (.5, .2)
			the_popup.open()
			the_popup.grid.add_widget(Button(text="Save project", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.workbench_manager.saveWorkbenchFile(the_popup, False, "primed"), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.the_label.text = "File name: "
			the_popup.the_label2.text = "Current directory: "
			the_popup.file_name.text = self.model_editor.workbench_manager.getCurrentBenchID()
			the_popup.file_name.bind(text = self.colourIfFileExists(the_popup.file_name, the_popup.file_name.text))
			self.colourIfFileExists(the_popup.file_name, the_popup.file_name.text)
			the_popup.file_name2.text = self.model_editor.workbench_dir
			the_popup.file_name2.bind(text = self.colourIfDirExists(the_popup.file_name2, the_popup.file_name2.text))
			self.colourIfDirExists(the_popup.file_name2, the_popup.file_name2.text)
			SaveGeneralPopup.target = the_target
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "new_workbench"):
            the_popup = AddItemPopup()
            the_popup.size_hint = (.5, .25)
            the_popup.open()
            AddItemPopup.target = the_target
            the_popup.the_label.color = [1, 1, 1, 1]
            the_popup.the_label.text = "Directory: "
            the_popup.the_label.font_size = App.get_running_app().label_font_size
            the_popup.the_text.text = self.model_editor.workbench_dir
            the_popup.the_text.font_size = App.get_running_app().label_font_size
            the_popup.the_label2.text = "Project name: "
            the_popup.the_label2.font_size = App.get_running_app().label_font_size
            the_popup.the_text2.text = "my_new_project.json"
            the_popup.the_text2.font_size = App.get_running_app().label_font_size
            button = Button(text="Create", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.model_editor.workbench_manager.newWorkbench(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = button
            the_popup.the_grid.add_widget(Button(text="Cancel", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: the_popup.cancel(), background_color=[0.65, 0.65, 0.8, 0.8]))
            
            the_popup.the_grid.add_widget(button)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "inspect_workbench"):
            the_popup = InspectWorkbenchPopup()
            the_popup.open()
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "load_graphs"):
			the_popup = LoadGeneralPopup()
			the_popup.size_hint = (.5, .2)
			the_popup.open()
			button = Button(text="Load", name="button", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.graph_manager.loadGraphsFile(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
			self.model_editor.yes_selection = button
			the_popup.grid.add_widget(button)
			the_popup.grid.add_widget(Button(text="Browse", name="button", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.browse_folder(the_popup.the_text, the_popup.the_text2), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.the_label.text = "File name: "
			the_popup.the_text.text = self.model_editor.graph_manager.generateFileName()
			the_popup.the_label2.text = "Current directory: "
			the_popup.the_text2.text = self.model_editor.current_graphs_dir
			LoadGeneralPopup.target = the_target
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "save_graphs"):
			the_popup = SaveGeneralPopup()
			the_popup.size_hint = (.5, .2)
			the_popup.open()
			button = Button(text="Save graph objects", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.graph_manager.saveGraphsFile(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
			self.model_editor.yes_selection = button
			the_popup.grid.add_widget(button)
			the_popup.the_label.text = "Graphs file name: "
			the_popup.file_name.mode = "file"
			the_popup.file_name.popup = the_popup
			the_popup.file_name.text = self.model_editor.graph_manager.current_graphs_file.split("/")[len(self.model_editor.graph_manager.current_graphs_file.split("/"))-1]
			the_popup.file_name.bind(text = self.model_editor.setValue)
			the_popup.the_label2.text = "Current directory: "
			the_popup.file_name2.mode = "dir"
			the_popup.file_name2.popup = the_popup
			the_popup.file_name2.text = self.model_editor.current_graphs_dir
			the_popup.file_name2.bind(text = self.model_editor.setValue)
			self.colourIfFileExists(the_popup.file_name, the_popup.file_name2.text+the_popup.file_name.text)
			self.colourIfDirExists(the_popup.file_name2, the_popup.file_name2.text)
			
			SaveGeneralPopup.target = the_target
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "edit_graphs"):
            the_popup = EditGraphsPopup()
            the_popup.open()
            the_popup.target = the_target
            self.model_editor.list_adapter = ListAdapter(data=self.model_editor.graph_manager.getGraphObjects(), selection_mode='single', cls=GraphObjectButton)
            self.model_editor.list_adapter.bind(on_selection_change=self.model_editor.graph_manager.showGraphProperties())
            self.model_editor.list_view = ListView(adapter=self.model_editor.list_adapter)
            the_popup.scroll_view.add_widget(self.model_editor.list_view)
            button_grid = GridLayout(cols=3)
            button_grid.row_force_default = True
            button_grid.row_default_height = the_popup.height / 15
            button_grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Add", on_press=lambda a: self.model_editor.graph_manager.addGraphObject()))
            button_grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Remove", on_press=lambda a: self.model_editor.graph_manager.removeGraphObject()))
            #button_grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="More info", on_press=lambda a: self.open_popup("graphs_info")))
            self.model_editor.graph_manager.showGraphProperties()
            the_popup.grid.add_widget(button_grid)
            
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "load_parameter_sweep"):
			the_popup = LoadGeneralPopup()
			the_popup.size_hint = (.5, .2)
			the_popup.open()
			yes_button = Button(text="Load", name="button", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.parameter_sweeper.loadParameterSweepFile(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
			self.model_editor.yes_selection = yes_button
			the_popup.grid.add_widget(yes_button)
			the_popup.grid.add_widget(Button(text="Browse", name="button", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.browse_folder(the_popup.the_text, the_popup.the_text2), background_color=[0.65, 0.65, 0.8, 0.8]))
			the_popup.the_label.text = "File name: "
			the_popup.the_text.text = self.model_editor.parameter_sweeper.generateFileName()
			the_popup.the_label2.text = "Current directory: "
			the_popup.the_text2.text = self.model_editor.current_parameter_sweep_dir
			LoadGeneralPopup.target = the_target
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "save_parameter_sweep"):
			the_popup = SaveGeneralPopup()
			the_popup.size_hint = (.5, .2)
			the_popup.open()
			yes_button = Button(text="Save parameter sweep objects", font_size=app.fontsize("button_font_size"), on_press= lambda a:self.model_editor.parameter_sweeper.saveParameterSweepFile(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
			self.model_editor.yes_selection = yes_button
			the_popup.grid.add_widget(yes_button)
			
			the_popup.the_label.text = "Sweeps file name: "
			the_popup.file_name.mode = "file"
			the_popup.file_name.popup = the_popup
			the_popup.file_name.text = self.model_editor.parameter_sweeper.current_parameter_file.split("/")[len(self.model_editor.parameter_sweeper.current_parameter_file.split("/"))-1]
			the_popup.file_name.bind(text = self.model_editor.setValue)
			the_popup.the_label2.text = "Current directory: "
			the_popup.file_name2.mode = "dir"
			the_popup.file_name2.popup = the_popup
			the_popup.file_name2.text = self.model_editor.current_parameter_sweep_dir
			the_popup.file_name2.bind(text = self.model_editor.setValue)
			self.colourIfFileExists(the_popup.file_name, the_popup.file_name2.text+the_popup.file_name.text)
			self.colourIfDirExists(the_popup.file_name2, the_popup.file_name2.text)
			
			SaveGeneralPopup.target = the_target
			self.model_editor.current_popup = the_popup
			return
        if(the_target == "edit_parameter_sweep"):
            the_popup = EditParameterSweepPopup()
            self.model_editor.current_popup = the_popup
            the_popup.open()
            the_popup.target = the_target
            self.model_editor.list_adapter = ListAdapter(data=self.model_editor.parameter_sweeper.getParameterSweepObjects(), selection_mode='single', cls=ParameterSweepObjectButton)
            self.model_editor.list_adapter.bind(on_selection_change=self.model_editor.parameter_sweeper.showParameterSweepProperties())
            self.model_editor.list_view = ListView(adapter=self.model_editor.list_adapter)
            the_popup.scroll_view.add_widget(self.model_editor.list_view)
            button_grid = GridLayout(cols=3)
            button_grid.row_force_default = True
            button_grid.row_default_height = the_popup.height / 15
            button_grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Add", on_press=lambda a: self.model_editor.parameter_sweeper.addParameterSweepObject()))
            button_grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Remove", on_press=lambda a: self.model_editor.parameter_sweeper.removeParameterSweepObject()))
            #button_grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="More info", on_press=lambda a: self.open_popup("parameter_sweep_info")))
            self.model_editor.parameter_sweeper.showParameterSweepProperties()
            the_popup.grid.add_widget(button_grid)
            
            return
        if(the_target == "run_parameter_sweep"):
            the_popup = RunParameterSweepPopup()
            the_popup.open()
            the_popup.target = the_target
            
            data = []
            attached = self.model_editor.parameter_sweeper.getAttachedParameterSweepObjects()
            for _id, _obj in attached.iteritems():
				data.append(_id)
	
            self.model_editor.attached_list_adapter = ListAdapter(data=data, selection_mode='single', cls=ParameterSweepObjectButton)
            self.model_editor.attached_list_adapter.bind(on_selection_change=self.model_editor.parameter_sweeper.showParameterSweepProperties())
            self.model_editor.attached_list_view = ListView(adapter=self.model_editor.attached_list_adapter)
            
            the_popup.scroll_view.add_widget(self.model_editor.attached_list_view)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "run_live_graphs"):
            the_popup = RunLiveGraphsPopup()
            the_popup.open()
            the_popup.target = the_target
            
            data = []
            attached = self.model_editor.graph_manager.getAttachedGraphObjects()
            for _id, _obj in attached.iteritems():
				data.append(_id)
	
            self.model_editor.attached_graph_list_adapter = ListAdapter(data=data, selection_mode='single', cls=GraphObjectButton)
            self.model_editor.attached_graph_list_adapter.bind(on_selection_change=self.model_editor.graph_manager.showGraphProperties())
            self.model_editor.attached_graph_list_view = ListView(adapter=self.model_editor.attached_graph_list_adapter)
            
            the_popup.scroll_view.add_widget(self.model_editor.attached_graph_list_view)
            
            app = App.get_running_app()
            
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "run_single_graph"):
            the_popup = RunAndAnalysePopup()
            self.model_editor.current_popup = the_popup
            the_popup.open()
            the_popup.target = the_target
            the_popup.grid.cols = 1;
            yes_button = FileBarButton(text="Run and plot", font_size=App.get_running_app().heading_font_size, on_press= lambda a:self.model_editor.runAndAnalyse(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = yes_button
            the_popup.grid.add_widget(yes_button)
            return
        if(the_target == "show_simlog"):
            the_popup = EmptyGridPopup()
            the_popup.open()
            the_popup.title = "Simulation run log"
            the_popup.target = the_target
            the_popup.size_hint = (.75, .6)
            logfile = self.model_editor.simulation_log_file
            the_text = open(logfile,"r").read()
            the_popup.grid.cols = 1
            scroll_view = ScrollView()
            scroll_view.add_widget(TextInput(size_hint_y=None, height=the_popup.height*4, multiline=True, readonly=True, text=the_text, font_size=app.fontsize("label_font_size")))
            the_popup.grid.add_widget(Label(size_hint_y=None, height=100, text="Displaying file ["+os.getcwd()+"/"+logfile+"]", font_size=app.fontsize("heading_font_size")))
            the_popup.grid.add_widget(scroll_view)
            return
        if(the_target == "show_stdout"):
			
            if not self.model_editor.config_tree:
				return
				
            the_popup = EmptyGridPopup()
            the_popup.open()
            the_popup.title = "Output log"
            the_popup.target = the_target
            the_popup.size_hint = (.75, .6)
            log_directory = self.model_editor.tree_manager.getEntryDataFrom(self.model_editor.config_file+"/results_dir", self.model_editor.master_tree)
            if not log_directory:
				log_directory = "logs/"
            logfile = log_directory + "stdout.txt"
            the_text = open(logfile,"r").read()
            the_popup.grid.cols = 1
            scroll_view = ScrollView()
            scroll_view.add_widget(TextInput(size_hint_y=None, height=the_popup.height*4, multiline=True, readonly=True, text=the_text, font_size=app.fontsize("label_font_size")))
            the_popup.grid.add_widget(Label(size_hint_y=None, height=100, text="Displaying file ["+os.getcwd()+"/"+logfile+"]", font_size=app.fontsize("heading_font_size")))
            the_popup.grid.add_widget(scroll_view)
            return
        if(the_target == "show_stderr"):
            if not self.model_editor.config_tree:
				return
            the_popup = EmptyGridPopup()
            the_popup.open()
            the_popup.title = "Error log"
            the_popup.target = the_target
            the_popup.size_hint = (.75, .6)
            
            log_directory = self.model_editor.tree_manager.getEntryDataFrom(self.model_editor.config_file+"/results_dir", self.model_editor.master_tree)
            if not log_directory:
				log_directory = "logs/"
            logfile = log_directory + "stderr.txt"
            the_text = open(logfile,"r").read() 
            the_popup.grid.cols = 1
            the_popup.grid.row_force_default = False
            scroll_view = ScrollView()
            scroll_view.add_widget(TextInput(size_hint_y=None, height=the_popup.height*4, multiline=True, readonly=True, text=the_text, font_size=app.fontsize("label_font_size")))
            the_popup.grid.add_widget(Label(size_hint_y=None, height=100, text="Displaying file ["+os.getcwd()+"/"+logfile+"]", font_size=app.fontsize("heading_font_size")))
            the_popup.grid.add_widget(scroll_view)
            return
        if(the_target == "manage_simulations"):
			the_popup = ManageSimulationsPopup()
			the_popup.size_hint = (0.75, 0.15)
			the_popup.open()
			
			return
        if(the_target == "render_realtime"):
			model_editor = qUtility.getModelEditorScreen()
			if not model_editor.master_tree:
				model_editor.closePopup()
				popup = AlertPopup()
				popup.size_hint = (0.75, 0.15)
				popup.title = "Notification"
				popup.the_text.text = "There's no config or model loaded"
				popup.the_text.font_size = App.get_running_app().fontsize("heading_font_size")
				popup.open()
				return
				
			the_popup = EmptyGridPopup()
			the_popup.open()
			the_popup.title = "Real-time visualisation"
			the_popup.target = the_target
			the_popup.size_hint = (.5, .6)
			the_popup.grid.cols = 2
            
            ## SHOW LIVE VISUALISATION?
            
			label1 = Label(text="Render live visualisation", font_size=app.fontsize("subheading_font_size"))
            
			config_gui_parameter = qUtility.getConfigName()+"/gui"
			
			is_gui_active = model_editor.tree_manager.getEntryDataFrom(config_gui_parameter, model_editor.master_tree)
			

			
			is_active = True
			if is_gui_active == "False" or not is_gui_active:
				is_active = False
				
			switch = Switch(active=is_active)
			switch.target = config_gui_parameter
			switch.bind(active=self.model_editor.editProperty)
			
			the_popup.grid.add_widget(label1)
			the_popup.grid.add_widget(switch)
			
			
            ## VISUALISATION WINDOW SIZE?
			label2 = Label(text="Visualisation window height", font_size=app.fontsize("subheading_font_size"))
			label3 = Label(text="Visualisation window width", font_size=app.fontsize("subheading_font_size"))
			
			config_view_height = qUtility.getConfigName()+"/view_height"
			config_view_width = qUtility.getConfigName()+"/view_width"
			
			current_height = model_editor.tree_manager.getEntryDataFrom(config_view_height, model_editor.master_tree)
			current_width = model_editor.tree_manager.getEntryDataFrom(config_view_width, model_editor.master_tree)
	
			if not type(current_width) == int:
				current_width = "1280"
				
			if not type(current_height) == int:
				current_height = "720"
				
			input_height = TextInput(text=current_height, font_size=app.fontsize("subheading_font_size"))
			input_width = TextInput(text=current_width, font_size=app.fontsize("subheading_font_size"))
			
			input_height.target = config_view_height
			input_width.target = config_view_width
			
			input_height.bind(text=self.model_editor.editProperty)
			input_width.bind(text=self.model_editor.editProperty)
            
			the_popup.grid.add_widget(label3)
			the_popup.grid.add_widget(input_width)
			the_popup.grid.add_widget(label2)
			the_popup.grid.add_widget(input_height)
			the_popup.grid.add_widget(TransparentLabel())
			the_popup.grid.add_widget(TransparentLabel())
			the_popup.grid.add_widget(TransparentLabel())
			the_popup.grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Apply", on_press=lambda a: self.model_editor.applyVisualisationChanges(the_popup)))
           
			return
        if(the_target == "render_image"):
            the_popup = RenderImagePopup()
            the_popup.open()
            the_popup.title = "Render image"
            the_popup.target = the_target
            return
        if(the_target == "render_video"):
            the_popup = RenderVideoPopup()
            the_popup.open()
            the_popup.title = "Render video"
            the_popup.target = the_target
            return
        if(the_target == "colour_scheme"):
            the_popup = EmptyGridPopup()
            the_popup.open()
            the_popup.target = the_target
            the_popup.size_hint = (.6, .4)
            
            self.model_editor.colour_manager.loadComponents(App.get_running_app().root)
            
            colour_scheme_label = Label(text="Select a colour scheme")
            colour_scheme_input = SpinnerWithTarget(text=self.model_editor.colour_manager.getCurrentSchemeId(), values=["light","dark"], background_color=[0.6, 0.58, 0.65, 0.75])
				
            the_popup.title = "Colour scheme"
            the_popup.grid.cols = 1
            inner_grid = GridLayout()
            inner_grid.cols = 2
            inner_grid.add_widget(colour_scheme_label)
            inner_grid.add_widget(colour_scheme_input)
            the_popup.grid.row_default_height = 20
            the_popup.grid.add_widget(inner_grid)
            the_popup.grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Apply", on_press=lambda a: self.model_editor.colour_manager.setColourScheme(str(colour_scheme_input.text))))
            #the_popup.grid.add_widget(CustButton(size_hint=(0.35, 0.17), text="Revert", on_press=lambda a: self.model_editor.colour_manager.revert()))
            
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "font_sizes"):
            app = App.get_running_app()
            the_popup = FontSizePopup()
            the_popup.open()
            the_popup.target = the_target
            the_popup.size_hint = (.6, .4)
            the_popup.bind(font_size=app.scaleText)
            app = App.get_running_app()
            the_popup.title = "Font scaling: " + str(((float(app.font_scaling) + 13)/25)*2)
            
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "jvm_settings"):
            the_popup = EmptyGridPopup()
            the_popup.open()
            the_popup.target = the_target
            the_popup.size_hint = (.75, .25)
            
            xms_label = Label(text="Initial RAM allocated for simulation (MBs)", font_size=App.get_running_app().fontsize("label_font_size"))
            xms = TextInput(text=str(self.model_editor.xms), font_size=App.get_running_app().fontsize("label_font_size"))
            xms.target = "xms"
            xms.bind(text=self.model_editor.bufferValue)
            
            xmx_label = Label(text="Maximum RAM permitted for simulation (MBs)", font_size=App.get_running_app().fontsize("label_font_size"))
            xmx = TextInput(text=str(self.model_editor.xmx), font_size=App.get_running_app().fontsize("label_font_size"))
            xmx.target = "xmx"
            xmx.bind(text=self.model_editor.bufferValue)
            
            the_popup.title = "Java Virtual Machine settings"
            the_popup.grid.cols = 2
            the_popup.grid.add_widget(xms_label)
            the_popup.grid.add_widget(xms)
            the_popup.grid.add_widget(xmx_label)
            the_popup.grid.add_widget(xmx)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "view_library"):
            the_popup = EmptyGridPopup()
            the_popup.open()
            the_popup.target = the_target
            return
        if(the_target == "view_library_mappings"):
            the_popup = FileTreePopup()
            the_popup.open()
            the_popup.target = the_target
            self.model_editor.current_popup = the_popup
            self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree)
            return
        if(the_target == "save_config"):
            the_popup = SaveGeneralPopup()
            the_popup.size_hint = (.5, .2)
            the_popup.open()
            button = FileBarButton(text="Save Config", font_size=App.get_running_app().heading_font_size, on_press= lambda a:self.model_editor.config_manager.saveConfigFile(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = button
            the_popup.grid.add_widget(button)

            the_popup.the_label.text = "Config file name: "
            the_popup.file_name.mode = "file"
            the_popup.file_name.popup = the_popup
            the_popup.file_name.text = self.model_editor.config_file
            the_popup.file_name.bind(text = self.model_editor.setValue)
            the_popup.the_label2.text = "Current directory: "
            the_popup.file_name2.mode = "dir"
            the_popup.file_name2.popup = the_popup
            the_popup.file_name2.text = self.model_editor.config_dir
            the_popup.file_name2.bind(text = self.model_editor.setValue)
            self.colourIfFileExists(the_popup.file_name, the_popup.file_name2.text+the_popup.file_name.text)
            self.colourIfDirExists(the_popup.file_name2, the_popup.file_name2.text)
			

            SaveGeneralPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "new_config"):
            the_popup = AddItemPopup()
            the_popup.size_hint = (.5, .25)
            the_popup.open()
            AddItemPopup.target = the_target
            the_popup.the_label.color = [1, 1, 1, 1]
            the_popup.the_label.text = "Directory: "
            the_popup.the_label.font_size = App.get_running_app().label_font_size
            the_popup.the_text.text = self.model_editor.config_dir
            the_popup.the_text.font_size = App.get_running_app().label_font_size
            the_popup.the_label2.text = "Config file: "
            the_popup.the_label2.font_size = App.get_running_app().label_font_size
            the_popup.the_text2.text = "my_new_config.json"
            the_popup.the_text2.font_size = App.get_running_app().label_font_size
            the_popup.the_grid.add_widget(Button(text="Cancel", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: the_popup.cancel(), background_color=[0.65, 0.65, 0.8, 0.8]))
            yes_button = Button(text="Create", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.model_editor.config_manager.createNewConfig(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = yes_button
            the_popup.the_grid.add_widget(yes_button)
            self.model_editor.current_popup = the_popup
            return
        elif(the_target == "load_config"):
            the_popup = LoadGeneralPopup()
            the_popup.size_hint = (.5, .3)
            the_popup.open()
            yes_button = FileBarButton(text="Load", font_size=App.get_running_app().heading_font_size, on_press= lambda a:self.model_editor.config_manager.loadConfig(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = yes_button
            the_popup.grid.add_widget(yes_button)
            the_popup.grid.add_widget(FileBarButton(text="Browse", font_size=App.get_running_app().heading_font_size, on_press= lambda a:self.model_editor.browse_folder(the_popup.the_text, the_popup.the_text2), background_color=[0.65, 0.65, 0.8, 0.8]))
            the_popup.the_text.text = self.model_editor.config_file
            the_popup.the_label.text = "Config file name: "
            the_popup.the_text2.text = self.model_editor.config_dir
            the_popup.the_label2.text = "Directory: "
            LoadGeneralPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        elif(the_target == "load_model"):
            the_popup = LoadModelPopup()
            the_popup.size_hint = (.5, .2)
            the_popup.the_text.text = "1_aggregation"
            the_popup.open()
            LoadModelPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        elif(the_target == "load_module"):
            the_key = None
            the_path = None
            
            ## if the load module is being called from a '+' button by a binding then get the module id (key) and path
            if info:
				the_key = info.get("the_key").replace(" ", "") # get the module id
				the_path = info.get("the_path")+"/".replace(" ", "") # get the module path
			
			## if this isn't being called from a '+', or it has but no key is provided, then get it from the selected tree node
            if not the_key:
				if not self.model_editor.selected:
					print "->Error! No selected node detected"
					return
				the_key = self.model_editor.selected.text
				the_path = self.model_editor.selected.path
				
            self.model_editor.target_node = the_path+the_key
            
            exists = False
            
            for valid in self.model_editor.valid_modules:
				exists = str(valid == the_key)
				
			# CHECK IF IT'S ONE OF THE VALID MODULES TO BUILD
            if not exists:
                self.open_popup(str(the_key))
                return
                
            ### ATTACH A MODULE TO AN INNER DEFINITION
            if self.model_editor.selected:
				if self.model_editor.selected.parent_node:
					if self.model_editor.selected.parent_node.text is not self.model_editor.model_file and not info:
						if(the_key == "samples" or the_key == "kinetic_factors" or the_key == "grid_samples"):
							the_popup = AddAModulePopup()
							the_popup.target = the_target
							self.model_editor.current_popup = the_popup
							self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree, the_key, "tree_view_button", 1)

						elif(the_key == "fluxes" or the_key == "chemical_fluxes" or the_key == "bacterial_fluxes"):
							defined_species = []
							the_list = []
							id_target = ""
							display_text = ""
							if "bactostat" in self.model_editor.selected.parent_node.text:
								id_target = "species_id"
								display_text = "Species id"
								defined_species = self.model_editor.tree_manager.getEntryFrom("species", self.model_editor.model_tree).get('data')
							elif "chemostat" in self.model_editor.selected.parent_node.text:
								id_target = "chemical_id"
								display_text = "Chemical id"
								defined_species = self.model_editor.tree_manager.getEntryFrom("chemicals", self.model_editor.model_tree).get('data')
							elif "chemical_source" in self.model_editor.selected.parent_node.text or "chemical_pool" in self.model_editor.select.parent_node.text or "chemical_sink" in self.model_editor.select.parent_node.text:
								id_target = "chemical_id"
								display_text = "Chemical id"
								defined_species = self.model_editor.tree_manager.getEntryFrom("chemicals", self.model_editor.model_tree).get('data')
							
							for an_entry in defined_species:
								for inner_entry in an_entry.get('data'):
									if id_target == inner_entry.get('id'):
										the_list.append(inner_entry.get('data'))
							
							the_popup = CreateFluxPopup()
							the_popup.title = "Create a flux"
							the_popup.target = the_target
							the_popup.label1.text = display_text
							the_popup.id_target = id_target
							the_popup.spinner.values = the_list
						elif(the_key == "membrane_fluxes"):
							the_list = []
							defined_species = self.model_editor.tree_manager.getEntryFrom("chemicals", self.model_editor.model_tree).get('data')
							
							for an_entry in defined_species:
								the_list.append(an_entry.get('id'))
							
							the_popup = CreateMembraneFluxPopup()
							the_popup.title = "Create a membrane flux"
							the_popup.target = the_target
							the_popup.spinner.values = the_list
							self.model_editor.current_popup = the_popup
							
							
						elif(the_key == "environment_interfaces"):
							the_popup = CreateEnvironmentInterfacePopup()
							the_popup.target = the_target
						elif(the_key == "sites"):
							the_popup = CreateSitePopup()
							the_popup.target = the_target	
						elif(the_key == "nodes" or the_key == "edges" or the_key == "reactions" or the_key == "species" or the_key == "kinetic_reactions" or the_key == "equations"):
							self.model_editor.addNewModuleProperty(the_key, None, self.model_editor.selected.path+the_key, None)
							return
						elif(the_key == "the_links"):
							defined_species = []
							the_list = []
							defined_species = self.model_editor.tree_manager.getEntryFrom("links", self.model_editor.model_tree).get('data')
							
							for an_entry in defined_species:
								the_id = self.model_editor.tree_manager.getEntryDataFrom("link_id", an_entry)
								the_list.append(an_entry.get('id'))
							
							the_popup = SelectModulePopup()
							the_popup.grid.add_widget(Button(text="Attach link to species", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: the_popup.addSelectedModule(the_popup), background_color=[0.59, 0.59, 0.65, 0.78]))
							the_popup.grid.add_widget(Button(text="Cancel", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: the_popup.dismiss(), background_color=[0.59, 0.59, 0.65, 0.78]))
							the_popup.title = "Attach a link to a species"
							the_popup.label.text = "Select the link to attach to this species (links are defined in the 'links' domain in the model)"
							the_popup.target = the_target
							the_popup.spinner.values = the_list
							the_popup.spinner.text = "...select a link"
						elif(the_key == "the_states"):
							defined_species = []
							the_list = []
							defined_species = self.model_editor.tree_manager.getEntryFrom("states", self.model_editor.model_tree).get('data')
							
							for an_entry in defined_species:
								the_id = self.model_editor.tree_manager.getEntryDataFrom("state_id", an_entry)
								the_list.append(an_entry.get('id'))

							the_popup = SelectModulePopup()
							the_popup.grid.add_widget(Button(text="Attach state to species", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: the_popup.addSelectedModule(the_popup), background_color=[0.59, 0.59, 0.65, 0.78]))
							the_popup.grid.add_widget(Button(text="Cancel", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: the_popup.dismiss(), background_color=[0.59, 0.59, 0.65, 0.78]))
							the_popup.title = "Attach a state to a species"
							the_popup.label.text = "Select the state to attach to this species (states are defined in the 'states' domain of the model)"
							the_popup.target = the_target
							the_popup.spinner.values = the_list
							the_popup.spinner.text = "...select a state"
							
						elif(the_key == "the_behaviours"):
							defined_modules = self.model_editor.tree_manager.getEntryFrom("behaviours", self.model_editor.model_tree).get('data')
							module_list = []
							for module in defined_modules:
								module_list.append(module.get('id'))
							
							the_popup = SelectModulePopup()
							the_popup.grid.add_widget(Button(text="Attach module to species", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: the_popup.addSelectedModule(the_popup), background_color=[0.59, 0.59, 0.65, 0.78]))
							the_popup.grid.add_widget(Button(text="Cancel", name="button", font_size=app.fontsize("button_font_size"), on_press=lambda a: the_popup.dismiss(), background_color=[0.59, 0.59, 0.65, 0.78]))
							the_popup.title = "Attach a behaviour to a species"
							the_popup.label.text = "Select the behaviour module to attach to this species (behaviour modules are defined in the 'behaviours' domain of the model)"
							the_popup.target = the_target
							the_popup.spinner.values = module_list
						if not the_popup:
							print "OpenPopup error ! Can not resolve a popup for key ["+the_key+"]"
							return
						the_popup.open()	
						#self.model_editor.current_popup = the_popup
						return
						
            the_popup = AddAModulePopup(info)
            the_popup.open()
            the_popup.target = the_target
            self.model_editor.current_popup = the_popup
            qUtility.loadLibrary(the_key, the_popup.tree, simbiotics_library_file)
           # self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree, the_key, "tree_view_button", 1)
            return
        elif(the_target == "add_species"):
            the_popup = AddSpeciesPopup()
            the_popup.open()
            AddSpeciesPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        elif(the_target == "add_custom"):
            the_popup = AddCustomPopup()
            the_popup.open()
            AddCustomPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        elif(the_target == "add_boundary"):
            the_popup = AddBoundaryPopup()
            the_popup.open()
            AddBoundaryPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "load_behaviour_module"):
            the_popup = LoadModuleFilePopup()
            the_popup.open()
            LoadModuleFilePopup.target = the_target
            self.model_editor.current_popup = the_popup
        if(the_target == "filebar_config" or the_target == "filebar_workbench" or the_target == "filebar_controls" or the_target == "filebar_search"):
            the_popup = EmptyGridPopup()
            the_popup.title = info
            the_popup.open()
            EmptyGridPopup.target = the_target
            self.generateAllFileBarButtonsFor(the_popup, the_target, info)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "save_model"):
            the_popup = SaveModelPopup()
            the_popup.size_hint = (.5, .25)
            the_popup.open()
            
            the_popup.file_name.mode = "file"
            the_popup.file_name.popup = the_popup
            the_popup.file_name.text = self.model_editor.model_file
            the_popup.file_name.bind(text = self.model_editor.setValue)
            the_popup.directory.mode = "dir"
            the_popup.directory.popup = the_popup
            the_popup.directory.text = self.model_editor.model_dir
            the_popup.directory.bind(text = self.model_editor.setValue)
            self.colourIfFileExists(the_popup.file_name, the_popup.directory.text+the_popup.file_name.text)
            self.colourIfDirExists(the_popup.directory, the_popup.directory.text)
			
            SaveModelPopup.target = the_target
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "new_parameter_sweep"):
            the_popup = AddItemPopup()
            the_popup.size_hint = (.5, .25)
            the_popup.open()
            AddItemPopup.target = the_target
            the_popup.the_label.color = [1, 1, 1, 1]
            the_popup.the_label.text = "Directory: "
            the_popup.the_label.font_size = App.get_running_app().label_font_size
            the_popup.the_text.text = self.model_editor.current_parameter_sweep_dir
            the_popup.the_text.font_size = App.get_running_app().label_font_size
            the_popup.the_label2.text = "Sweep file name: "
            the_popup.the_label2.font_size = App.get_running_app().label_font_size
            the_popup.the_text2.text = "my_new_sweeps.json"
            the_popup.the_text2.font_size = App.get_running_app().label_font_size
            the_popup.the_grid.add_widget(Button(text="Cancel", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: the_popup.cancel(), background_color=[0.65, 0.65, 0.8, 0.8]))
            button = Button(text="Create", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.model_editor.parameter_sweeper.newParameterSweep(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = button
            the_popup.the_grid.add_widget(button)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "new_graphs"):
            the_popup = AddItemPopup()
            the_popup.size_hint = (.5, .25)
            the_popup.open()
            AddItemPopup.target = the_target
            the_popup.the_label.color = [1, 1, 1, 1]
            the_popup.the_label.text = "Directory: "
            the_popup.the_label.font_size = App.get_running_app().label_font_size
            the_popup.the_text.text = self.model_editor.current_graphs_dir
            the_popup.the_text.font_size = App.get_running_app().label_font_size
            the_popup.the_label2.text = "Graphs file name: "
            the_popup.the_label2.font_size = App.get_running_app().label_font_size
            the_popup.the_text2.text = "my_new_graphs.json"
            the_popup.the_text2.font_size = App.get_running_app().label_font_size
            the_popup.the_grid.add_widget(Button(text="Cancel", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: the_popup.cancel(), background_color=[0.65, 0.65, 0.8, 0.8]))
            button = Button(text="Create", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.model_editor.graph_manager.newGraphs(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = button
            the_popup.the_grid.add_widget(button)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "new_model"):
            the_popup = AddItemPopup()
            the_popup.size_hint = (.5, .25)
            the_popup.open()
            AddItemPopup.target = the_target
            the_popup.the_label.color = [1, 1, 1, 1]
            the_popup.the_label.text = "Directory: "
            the_popup.the_label.font_size = App.get_running_app().label_font_size
            the_popup.the_text.text = self.model_editor.model_dir
            the_popup.the_text.font_size = App.get_running_app().label_font_size
            the_popup.the_label2.text = "Model file name: "
            the_popup.the_label2.font_size = App.get_running_app().label_font_size
            the_popup.the_text2.text = "my_new_model.json"
            the_popup.the_text2.font_size = App.get_running_app().label_font_size
            the_popup.the_grid.add_widget(Button(text="Cancel", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: the_popup.cancel(), background_color=[0.65, 0.65, 0.8, 0.8]))
            button = Button(text="Create", name="button", font_size=App.get_running_app().button_font_size, on_press=lambda a: self.model_editor.model_manager.newModel(the_popup), background_color=[0.65, 0.65, 0.8, 0.8])
            self.model_editor.yes_selection = button
            the_popup.the_grid.add_widget(button)
            self.model_editor.current_popup = the_popup
            return
        if(the_target == "edit_model" or the_target == "example_model"):
            the_popup = OpenEditModelPopup()
            the_popup.open()
            self.model_editor.current_popup = the_popup
            OpenEditModelPopup.target = the_target
            
            button = Button(text="load", font_size=app.fontsize("subheading_font_size"), background_color=[0.65, 0.65, 0.8, 0.8], on_press=lambda a: self.model_editor.model_manager.loadModel(the_popup))
            self.model_editor.yes_selection = button
            the_popup.inner_grid.add_widget(button)
            
            the_popup.the_dir.text = "examples/models/"
            the_popup.the_text.text = "1_aggregation"
            self.generateAllFileBarButtonsFor(the_popup, the_target, info)
            self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree, "example_models", "load_example_button")
            #self.model_editor.tree_manager.loadJSONIntoTree(simbiotics_library_file, [], the_popup.tree2, "example_benches", "load_example_button")
            OpenEditModelPopup.target = the_target
            
            return

        if not self.model_editor.selected:
            return

        if not self.model_editor.selected.parent_node:
            return

        if not the_popup:
            the_popup = AddCustomPopup()
            the_popup.open()
            AddCustomPopup.target = the_target
            self.model_editor.current_popup = the_popup
            print "Error! Could not open popup for target["+str(the_target)+"] - showing 'Add Custom' instead."
            return
        self.generateAllModuleButtonsFor(the_popup, self.model_editor.selected.path, self.model_editor.selected.text, self.model_editor.selected.parent_node.text)
  
   
    def generateAllFileBarButtonsFor(self, the_popup, the_target, info):
        app = App.get_running_app()
        
        ## render the interface description if there is one (explaining to the 
        interface_description = qUtility.getModelEditorScreen().description_manager.getDescriptionForInterface(info)
        shift = 0
        if interface_description:
			shift = .1
			the_popup.grid.add_widget(WrappedLabel(text=interface_description, halign='center', font_size=app.fontsize("subsubheading_font_size")))
			
        if(info == "Help"):
            the_popup.size_hint = (.5, .3 + shift)
            the_popup.grid.cols = 1
            #the_popup.grid.add_widget(FileBarButton(text="Settings", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("filebar_config", "Settings"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Controls", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("controls_shortcuts", "Controls"), background_color=[0.45, 0.45, 0.52, 0.7]))
            #the_popup.grid.add_widget(FileBarButton(text="Controls", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("filebar_config", "Controls"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="About", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("filebar_config", "About"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        if(info == "Search"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Search for a definition to add a module to", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.openSearch({'mode':'roots'}, the_popup), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Search for a defined module in the model", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.openSearch({'mode':'all'}, the_popup), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Search for an interface component", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.openSearch({'mode':'interface'}, the_popup), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        if(info == "Controls"):
            the_popup.size_hint = (.5, .3 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Walkthroughs/tutorials", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.displayTutorials(the_popup), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Keyboard shortcuts", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("controls_shortcuts", "Keyboard shortcuts"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        if(info == "Workbench"):
            the_popup.size_hint = (.5, .5 + shift)
            the_popup.title = "Project"
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="New Project", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("new_workbench", "New Workbench"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Load Project", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("load_workbench", "Load Workbench"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Save Project", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("save_all_changes_as"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Inspect Project", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("inspect_workbench", "Inspect Workbench"), background_color=[0.45, 0.45, 0.52, 0.7]))   
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7])) 
        if(info == "Settings"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            #the_popup.grid.add_widget(FileBarButton(text="Colour scheme", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("colour_scheme"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Font sizes", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("font_sizes"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Save settings", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("save_changes_mode"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="JVM settings", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("jvm_settings"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Library"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Library", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("view_library"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Bindings", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("view_library_mappings"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Reload library", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.loadLibraryTree(), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Config"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="New Config", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("new_config"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Load Config", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("load_config"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Save Config", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("save_config"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
            #the_popup.grid.add_widget(FileBarButton(text="Config details", on_press= lambda a:self.open_popup("config_details"), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Model"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="New Model", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("new_model", "New Model"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Load Model", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("example_model", "Load Model"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Save Model", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("save_model", "Save Model"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Run"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Run", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.runModel(), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Run with live graph plotting", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("run_live_graphs"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Run parameter sweep", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("run_parameter_sweep"), background_color=[0.45, 0.45, 0.52, 0.7]))
#the_popup.grid.add_widget(FileBarButton(text="Manage simulations", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("manage_simulations"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Graphs"):
            the_popup.size_hint = (.5, .5 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Create/edit graph objects", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("edit_graphs"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="New graphs", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("new_graphs"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Load graphs", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("load_graphs"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Save graphs", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("save_graphs"), background_color=[0.45, 0.45, 0.52, 0.7]))
            #the_popup.grid.add_widget(FileBarButton(text="Run with live graph plotting", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("run_live_graphs"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Parameter Sweep"):
            the_popup.size_hint = (.5, .5 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Create/edit parameter sweep objects", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("edit_parameter_sweep"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="New parameter sweeps", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("new_parameter_sweep"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Load parameter sweeps", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("load_parameter_sweep"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Save parameter sweeps", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("save_parameter_sweep"), background_color=[0.45, 0.45, 0.52, 0.7]))
            #the_popup.grid.add_widget(FileBarButton(text="Run parameter sweep", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("run_parameter_sweep"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "About"):
			the_popup.grid.add_widget(TextInput(colour=[0.0, 0.0, 0.0, 1.0], readonly=True, size_hint=(None, None), height=the_popup.height, width=the_popup.width, font_size=app.fontsize("button_font_size"), text=self.model_editor.description_manager.getAboutInfo()))
			full_path = info
			the_popup.target = full_path
        elif(info == "Log"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Simbiotics output", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("show_stdout"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Simbiotics errors", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("show_stderr"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Simulation history", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("show_simlog"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        elif(info == "Visualisation"):
            the_popup.size_hint = (.5, .4 + shift)
            the_popup.grid.cols = 1
            the_popup.grid.add_widget(FileBarButton(text="Real-time visualisation", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("render_realtime"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Post-simulation image rendering", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("render_image"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Post-simulation video rendering", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.open_popup("render_video"), background_color=[0.45, 0.45, 0.52, 0.7]))
            the_popup.grid.add_widget(FileBarButton(text="Back", font_size=app.fontsize("heading_font_size"), on_press= lambda a:self.model_editor.closePopup(), background_color=[0.45, 0.45, 0.52, 0.7]))
        
        self.model_editor.current_popup = the_popup

		
    def generateAllModuleButtonsFor(self, the_popup, path, node_id, parent_id):
        if the_popup.grid:
            if not node_id == "behaviours":
                the_popup.grid.add_widget(ComplexModuleAddButton(text="Custom", name="button"))

    def displayTutorials(self, popup):
		popup.dismiss()
		self.open_popup("tutorial")
