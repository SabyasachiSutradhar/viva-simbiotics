from kivy.properties import BooleanProperty
from kivy.app import App
from kivy.base import runTouchApp
from kivy.uix.image import Image
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.properties import ObjectProperty, StringProperty
from kivy.core.window import Window
from kivy.uix.behaviors import DragBehavior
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
from kivy.uix.checkbox import CheckBox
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
from kivy.uix.togglebutton import ToggleButton
from kivy.core.window import Window
from kivy.animation import Animation
from kivy.uix.splitter import Splitter
from kivy.graphics import *
import copy
from kivy.uix.widget import Widget
from kivy.properties import ListProperty, NumericProperty, BooleanProperty, ObjectProperty

from kivy.uix.tabbedpanel import TabbedPanel, TabbedPanelHeader, TabbedPanelItem

from kivy.clock import Clock
import qUtility

class SpinnerWithTarget(Spinner):
	target = ""

################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
#		   Labels, Text Inputs, and Buttons (not tree buttons)
################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!


class LineRectangle(Widget):
	pass
		
class MyCheckBox(CheckBox):
	pass
	
class Tooltip(Label):
	pass
	
class WrappedLabel(Label):
	pass
	
class MySwitch(Switch):
	next = None
	
	def setNext(self, next):
		self.next = next
		
	def _keyboard_on_key_down(self, window, keycode, text, modifiers):
		key, key_str = keycode
		if key == 9:
			if self.next is not None:
				#pass
				self.next.focus = True
				app = App.get_running_app()
				app.root.get_screen("model_edit").display_manager.selected_text_input = self.next
				if isinstance(self.next, MyTextInput):
					self.next.select_all()
		else:
			super(MySwitch, self)._keyboard_on_key_down(window, keycode, text, modifiers)
            
class MyToggleButton(ToggleButton):
	next = None
	
	def setNext(self, next):
		self.next = next
		
	def _keyboard_on_key_down(self, window, keycode, text, modifiers):
		key, key_str = keycode
		if key == 9:
			if self.next is not None:
				#pass
				self.next.focus = True
				app = App.get_running_app()
				app.root.get_screen("model_edit").display_manager.selected_text_input = self.next
				if isinstance(self.next, MyTextInput):
					self.next.select_all()
		else:
			super(ToggleButton, self)._keyboard_on_key_down(window, keycode, text, modifiers)
	
	def editPropertyTouch(self, touch):
		App.get_running_app().root.get_screen("model_edit").editPropertyTouch(self, touch)
				
class MyTextInput(TextInput):
    full_path = ""
    potential_bind_list = None
    is_concatted = False
    is_lenient = False
    the_type = False
    target = None
    b_bindings = None
    b_binding_library = None
    b_property_focus = None
    c_binding = 0
    default_colour = [1, 1, 1, 1]
    tooltip = None
    popup = None
    
    def __init__(self, *args, **kwargs):
        self.next = kwargs.pop('next', None)
        super(MyTextInput, self).__init__(*args, **kwargs)

    def setNext(self, next):
        self.next = next
         
    def addText(self, buffer):
		if buffer:			
			for item in buffer:	
				keycode = item[1]
				self.text = self.text + keycode
		qUtility.getModelEditorScreen().keyboard_manager.buffer = []
				        
    def _keyboard_on_key_down(self, window, keycode, text, modifiers):
        key, key_str = keycode
        if key == 9:
			if self.next is not None:
				self.next.focus = True
				app = App.get_running_app()
				app.root.get_screen("model_edit").display_manager.selected_text_input = self.next
				if isinstance(self.next, MyTextInput):
					self.next.select_all()
				if isinstance(self.next, ToggleButton):
					self.next.trigger_action(duration=0.1)
        else:
            super(MyTextInput, self)._keyboard_on_key_down(window, keycode, text, modifiers)
    
    def on_focus(self, instance, value):
		if value:
			qUtility.getModelEditorScreen().display_manager.selected_text_input = instance
		else:
			screen = qUtility.getModelEditorScreen()
			#if screen.search_box:
				#screen.closeSearchBox()
				
		return super(MyTextInput, self).on_focus(instance, value)
        
    def on_touch_down(self, touch):
		app = App.get_running_app()
		app.root.get_screen("model_edit").display_manager.selected_text_input = self.next
		return super(MyTextInput, self).on_touch_down(touch)   
		    
    def initialise(self, module_id):	
		Window.bind(mouse_pos=self.on_mouse_pos)
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		the_tip = screen.description_manager.getTip(module_id)
		the_type = screen.getType(module_id)
		self.setTooltip(Tooltip(text=str(the_tip)+" ("+str(the_type)+")", font_size=app.fontsize("label_font_size")))
        
    def setTooltip(self, tooltip):
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		if self.tooltip:
			self.close_tooltip()
		self.tooltip = tooltip
		screen.setTooltip(tooltip)
		     
    def on_mouse_pos(self, *args):
        if not self.get_root_window():
            return
        pos = args[1]
        self.tooltip.pos = pos
        Clock.unschedule(self.display_tooltip) # cancel scheduled event since I moved the cursor
        self.close_tooltip() # close if it's opened
        if self.collide_point(*self.to_widget(*pos)):
            Clock.schedule_once(self.display_tooltip, 1)

    def close_tooltip(self, *args):
        Window.remove_widget(self.tooltip)
        
    def display_tooltip(self, *args):
        Window.add_widget(self.tooltip)
        qUtility.getModelEditorScreen().tooltip = self.tooltip


    def edit(self):
        app = App.get_running_app()
        screen = app.root.get_screen('model_edit')
        variable = screen.full_path
        value = screen.ids.model_display_data.text
     
        if "{" in value:
            return
        if value == None:
            return
        if value == "None":
            return
        if value == "[]" or value == '[]':
            return
        #if isinstance(value, unicode):
        #    value = value.encode("utf-8")
        the_map = screen.edited
        the_map[variable] = value
        #print "Edited values: " + str(screen.edited)


class SearchInput(TextInput):
	
	func = None
	args = None
        
	def on_focus(self, instance, value):
		self.text = ""
		if not value:
			qUtility.getModelEditorScreen().search_box = None
			screen = qUtility.getModelEditorScreen()
			if qUtility.isAPopupOtherThanLibrary(screen):
				screen.closePopup()
			return super(SearchInput, self).on_focus(instance, value)
		self.func(self.args)
		return super(SearchInput, self).on_focus(instance, value)
	
	def on_text(self, instance, value):
		self.text = ""
	
class CustLabel(Label):
    pass
    
class TransparentLabel(Label):
    pass

class ModuleAddButton(Button):
    pass

class FileBarButton(Button):
    pass

class AppendButton(Button):
	target = None

	def __init__(self, target=None, **kwargs):
		super(Button, self).__init__(**kwargs)
		self.target = target
		
	
	
class CustButton(Button):
    pass
    
class ComplexModuleAddButton(Button):
    destination = ""

    def __init__(self, destination=None, **kwargs):
        super(Button, self).__init__(**kwargs)
        self.destination = destination

class CustomDropDown(DropDown):
    pass

 
class GraphObjectButton(ListItemButton):
    def on_release(self, *args, **kwargs):
		App.get_running_app().root.get_screen("model_edit").graph_manager.showGraphProperties(self, args, kwargs)
		 
class ParameterSweepObjectButton(ListItemButton):
    def on_release(self, *args, **kwargs):
		App.get_running_app().root.get_screen("model_edit").parameter_sweeper.showParameterSweepProperties(self, args, kwargs)

################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
#		   Bubble and Popup Widgets
################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!


class cut_copy_paste(Bubble):
    pass

class add_module(Bubble):
    pass
    
class add_module_minus_only(Bubble):
    pass
    
class add_module_plus_only(Bubble):
    pass
        
class ModelScreenPopup(Popup):
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
  
class CheckRemovePopup(Popup):
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
      
class FontSizePopup(Popup):
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class FileTreePopup(Popup):
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
    
class AlertPopup(Popup):
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class ViewMoreInfoPopup(Popup):
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class AddAModulePopup(Popup):
    popup_id = "add_module_popup"
    
    
    def __init__(self, info=None, **kwargs):
        super(Popup, self).__init__(**kwargs)
        self.info = info
        screen = App.get_running_app().root.get_screen("model_edit")
        screen.postEvent({"cmd":"new_module"})
        
        qUtility.getModelEditorScreen().display_manager.selected_text_input = None
       # self.search_input.bind(on_touch_down=screen.openSearch({'mode':'all'}))
      
   
    def on_touch_down(self, touch):
        if not self.collide_point(*touch.pos):
            qUtility.getModelEditorScreen().closePopup() 
            return
        return super(Popup, self).on_touch_down(touch)
                  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
        
    def on_focus(instance, value):
		if not value:
			if qUtility.getModelEditorScreen().search_box:
				return
			else:
				self.dismiss()
				super(AddAModulePopup, self).on_focus(instance, value)

    def addSelectedModule(self, popup):
        app = App.get_running_app()
        screen = app.root.get_screen('model_edit')
        if not popup.tree.selected_node:
			return
        module_id = popup.tree.selected_node.text
        
        if screen.current_template and not screen.current_popup:
			
			path = popup.tree.selected_node.path
			screen.addModuleToGeneral(module_id, screen.current_template, path)
        else:
			if not screen.current_popup:
				print "AddSelectedModule error ! can not find the popup box"
				return
			if not screen.current_popup.tree:
				print "AddSelectedModule error ! can not find the tree in the popup box"
				return
			if not screen.current_popup.tree.selected_node:
				print "AddSelectedModule error ! there is no node selected in the tree"
				return
				
			ze_path = popup.tree.selected_node.path+module_id+"/"
			
			module_id = ""
			for a_property in screen.current_template:
				if "_id" in a_property.get("id") and screen.isIDforModule(ze_path+a_property.get("id")):
					module_id = a_property.get("data")
					break
			
			#if not :
			#	module_id = ""
			#
			#print "\n\n RESOLVED TEXT MODuLE ID: " + str(module_id) + "\n\n"
			if module_id == None or module_id == "":
				module_id = screen.current_popup.tree.selected_node.text
			#	for a_property in screen.current_template:
			#		if "_id" in a_property.get("id"):
			#			a_property["data"] = module_id
			#			print "\n\n\n\n DONE: \t" +  str(a_property.get("data")) + "\n\n\n"
				
			path = screen.current_popup.tree.selected_node.path
			#module_id = module_id.replace(": "+str(screen.current_popup.tree.selected_node.value), "")
			
			screen.display_manager.defocusAndRemove()
			info = {}
			info["the_name"] = screen.current_popup.tree.selected_node.text
			if self.info:
				info["the_property"] = self.info.get("the_property")
				info["the_property_path"] = self.info.get("the_property_path")
			screen.addModuleTo(module_id, path, 0, None, info)
			screen.closePopup()
	
class MyTabbedPanelItem(TabbedPanelItem):
	pass
	
class Separator(Widget):
	pass
	
class HSeparator(Separator):
	pass
	
class VSeparator(Separator):
	pass
	
class DisplayLabel(Label):
	pass
	
class BuilderPopup(Popup):
	def __init__(self, info, **kwargs):
		super(Popup, self).__init__(**kwargs)
		self.info = info
                  

	def onDismiss(self, instance):
		screen = qUtility.getModelEditorScreen()
		screen.current_popup = None	
		return False
        
class FocusGraphPropertyPopup(Popup):
	def __init__(self, id, info, **kwargs):
		super(Popup, self).__init__(**kwargs)
		self.info = info
		self.id = id
		graph = info.get("target")
		the_key = graph._path+graph._target
		app = App.get_running_app()
		
		grid = GridLayout()
		grid.size_hint = (1, 1)
		
		sample_titles = app.root.get_screen("model_edit").graph_manager.resolveSampleTitles(the_key)
		spinner = SpinnerWithTarget(text="...", font_size=app.fontsize("subheading_font_size"), values=sample_titles, background_color=[0.6, 0.58, 0.65, 0.75])
		
		value = ""
		if self.id == "x_id":
			value = graph._x_id
			spinner.bind(text=app.root.get_screen("model_edit").spinnerSelection)
		if self.id == "y_ids":
			value = graph._y_ids
			spinner.bind(text=app.root.get_screen("model_edit").spinnerSelectionConcat)
			
		label = Label(text=str(id), font_size=app.fontsize("subheading_font_size"))
		text_input = TextInput(text=value, multiline=True, font_size=app.fontsize("subheading_font_size"))
		spinner.target = text_input
		grid.cols = 1
		inner_grid = GridLayout()
		inner_grid.cols = 3
		inner_grid.add_widget(label)
		inner_grid.add_widget(text_input)
		inner_grid.add_widget(spinner)
		grid.add_widget(inner_grid)
		grid.add_widget(TransparentLabel())
		button_grid = GridLayout()
		button_grid.cols = 2
		button_grid.add_widget(Button(text="Apply", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.applyProperty(self, text_input, graph), background_color=[0.6, 0.58, 0.65, 0.75]))
		button_grid.add_widget(Button(text="Cancel", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.cancelProperty(self), background_color=[0.6, 0.58, 0.65, 0.75]))
		grid.add_widget(button_grid)
		self.add_widget(grid)
	
	def applyProperty(self, popup, text_input, graph):
		popup.dismiss()
		screen = App.get_running_app().root.get_screen("model_edit")
		if self.id == "x_id":
			graph._x_id = text_input.text
		if self.id == "y_ids":
			graph._y_ids = text_input.text
		screen.graph_manager.showGraphProperties()
		
		
	def cancelProperty(self, popup):
		popup.dismiss()
	                  

	def onDismiss(self, instance):
		screen = qUtility.getModelEditorScreen()
		screen.current_popup = None			
		return False
class FocusPropertyPopup(Popup):
	
	info = None
	
		
	def __init__(self, info, **kwargs):
		super(Popup, self).__init__(**kwargs)
		self.info = info
		
		app = App.get_running_app()
		
		grid = GridLayout()
		grid.size_hint = (1, 1)
		
		concat = info.get("concat")
		read_only = info.get("read_only")
		if read_only == None:
			read_only = False
		full_path = info.get("full_path")
		unfocussed_text_input = info.get("unfocussed_text_input")
		label = Label(text=info.get("id"), font_size=app.fontsize("subheading_font_size"))
		text_input = TextInput(text=info.get("unfocussed_text_input").text, readonly=read_only, multiline=True, font_size=app.fontsize("subheading_font_size"))
		
		grid.cols = 1
		inner_grid = GridLayout()
		if info.get("has_bindings"):
			module_id = text=info.get("id")
			screen = app.root.get_screen("model_edit")
			list_display = screen.getAllPotentialBindings(module_id)
			spinner = SpinnerWithTarget(text="...", font_size=app.fontsize("property_font_size"), values=list_display, background_color=[0.6, 0.58, 0.65, 0.75])
			spinner.target = text_input
			if concat:
				spinner.bind(text=screen.spinnerSelectionConcat)
			else:
				spinner.bind(text=screen.spinnerSelection)
			
			inner_grid.cols = 4
			inner_grid.add_widget(label)
			inner_grid.add_widget(text_input)
			inner_grid.add_widget(spinner)
			inner_grid.row_force_default = False
				
			add_module_button = True
			if screen.current_popup:
				if hasattr(screen.current_popup, "popup_id"):
					if screen.current_popup.popup_id == "add_module_popup":
							add_module_button = False
			if add_module_button:
				items = {}
				items["focussed_text_input"] = text_input
				items["spinner"] = spinner
				new_button = Button(size_hint_x=None, width=120, text="+", font_size=app.fontsize("button_font_size"), on_press=lambda a: screen.addModuleShortcut(module_id, screen.parents.get(module_id), full_path, items), background_color=[0.6, 0.58, 0.65, 0.75])
				inner_grid.add_widget(new_button)

	
		else:
			inner_grid.cols = 2
			inner_grid.add_widget(label)
			inner_grid.add_widget(text_input)
		grid.add_widget(inner_grid)
		grid.add_widget(TransparentLabel())
			
		button_grid = GridLayout()
		if not read_only:
			button_grid.cols = 2
			button_grid.add_widget(Button(text="Apply", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.applyProperty(self, full_path, text_input, unfocussed_text_input), background_color=[0.6, 0.58, 0.65, 0.75]))
			button_grid.add_widget(Button(text="Cancel", font_size=app.fontsize("subheading_font_size"), on_press=lambda a: self.cancelProperty(self), background_color=[0.6, 0.58, 0.65, 0.75]))
		else:
			button_grid.cols = 1
			button_grid.add_widget(Label(text="This property is only editable when creating the module", font_size=app.fontsize("heading_font_size")))
		grid.add_widget(button_grid)
		self.add_widget(grid)
	
	def applyProperty(self, popup, full_path, text_input, unfocussed_text_input):
		popup.dismiss()
		screen = App.get_running_app().root.get_screen("model_edit")
		screen.tree_manager.updateEntryIn(full_path, text_input.text, screen.master_tree.get("data"))
		unfocussed_text_input.text = text_input.text
		screen.display_manager.updatePropertyWindow()
		
		
	def cancelProperty(self, popup):
		popup.dismiss()
	  

	def onDismiss(self, instance):
		screen = qUtility.getModelEditorScreen()
		screen.current_popup = None	
		return False
class InspectWorkbenchPopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class OpenEditModelPopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False

class BrowsePopup(Popup):
    target = ""
		
    def select_file(self, file_viewer):
        selection = file_viewer.selection
        full_path = file_viewer.path
        if not selection:
			self.dismiss()
			return
        if len(selection) < 1:
			self.dismiss()
			return
        path = selection[0]
        if not path:
			self.dismiss()
			return
		
        self.target.text = str(path)
        self.dismiss()
  

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class CustomPopup(Popup):
    target = ""
    the_dir = None
    overload_dir = BooleanProperty(True)
    
    def getDirectory(self, tokens):
		the_path = ""
		for x in range(len(tokens)-1):
			if x == 0:
				continue
			the_path = the_path + "/" +tokens[x]
		return str(the_path)+"/"
		
    def getModel(self, tokens):
		return str(tokens[len(tokens)-1])[:-2]
		
		
    def select_model(self, selection, overload_dir=True):
        path = str(selection)
        self.target.text = path
        if overload_dir:
			tokens = path.split("/")
			try:
				self.the_dir.text = self.getDirectory(tokens)
			except:
				pass
			self.target.text = self.getModel(tokens)
			
        #self.update_target(str(the_path))
        self.dismiss()

	
    def update_target(self, the_path):
       app = App.get_running_app()
       screen = app.root.get_screen('simbiotics')
       
       if isinstance(self.target, basestring):
		   if self.target == "model_file":
			   screen.ids.model_file_input.text = path
		   if self.target == "config_file":
			   screen.ids.config_file_input.text = path
		   if self.target == "parameter_file":
			   screen.ids.parameter_file_input.text = path
		   if self.target == "results_directory":
			   screen.ids.results_directory_input.text = path
       else:
		   self.target.image_file.text = path.replace("']", "")
  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class RunPopup(Popup):
    target = ""
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False

class ManageSimulationsPopup(Popup):
    def onDismiss(self, instance):
		screen = qUtility.getModelEditorScreen()
		screen.closePopup()
		return False
	
class EmptyGridPopup(Popup):
    target = ""
    popup_id = "empty_grid"
    
    
    def __init__(self, popup_id=None, **kw):
		self.popup_id = popup_id
		super(EmptyGridPopup, self).__init__(**kw)
                    
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
        
    def cancel(self):
        self.dismiss()
        app = App.get_running_app()
        screen = app.root.get_screen(app.root.current)
        if screen:
            screen.closePopup()


class EditGraphsPopup(Popup):
    target = ""
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
    
class EditParameterSweepPopup(Popup):
    target = ""
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
    
class RunLiveGraphsPopup(Popup):
    target = ""
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
    
class RunParameterSweepPopup(Popup):
    target = ""
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return True
    
class RunAndAnalysePopup(Popup):
    target = ""
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False

class CreateEnvironmentInterfacePopup(Popup):
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class CreateMembraneFluxPopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class CreateSitePopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class SelectDefinition(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
	
class CreateFluxPopup(Popup):
	target_id = None

	def onDismiss(self, instance):
		screen = qUtility.getModelEditorScreen()
		screen.current_popup = None	
		return False
        
class SelectModulePopup(Popup):
    target = ""
    
    def addSelectedModule(self, popup=None):
		selected_id = self.spinner.text
		
		if popup:
			popup.dismiss()
		
		if "...select a " in selected_id:
			return
			
		print "Added the selected module"
		app = App.get_running_app()
		screen = app.root.get_screen('model_edit')
		path = screen.ids.model_tree.selected_node.path
	
	
		print "Creating [module_id="+selected_id+", node="+screen.target_node+", path="+path+"]"
		data = {}
		data['id'] = selected_id
		data['data'] = []
		screen.tree_manager.appendEntry(screen.target_node, data)
		screen.closePopup()
		screen.refreshTree()
		
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
class NewWorkbenchPopup(Popup):
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False		
    
class SaveGeneralPopup(Popup):
	mode = ""
	
	def getDir(self):
		return self.file_name2.text

	def onDismiss(self, instance):
		screen = qUtility.getModelEditorScreen()
		screen.current_popup = None	
		return False
		
class SaveModelPopup(Popup):
    def getDir(self):
		return self.directory.text

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class LoadGeneralPopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
    
class LoadModelPopup(Popup):
    target = ""

    def loadModel(self): 
        app = App.get_running_app()
        screen = app.root.get_screen('model_edit')
        screen.model_file = self.the_text.text
        screen.loadConfig(self)
        screen.closePopup()

    def browse(self, the_target):
        the_popup = CustomPopup()
        the_popup.open()
        CustomPopup.target = the_target

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class LoadModulePopup(Popup):
    target = ""
    the_file_selector = None

    def loadModel(self): 
        app = App.get_running_app()
        screen = app.root.get_screen('model_edit')
        screen.model_file = self.the_text.text
        screen.loadModel()
        screen.closePopup()

    def loadModule(self, the_target):
        the_popup = CustomPopup()
        the_popup.open()
        CustomPopup.target = the_target

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		

class LoadModuleFilePopup(Popup):
    target = ""

    def select_module(self, selection):
        path = str(selection)
        tokens = path.split("/")
        the_path = ""
        for x in range(len(tokens)):
            if x == 0:
                continue
            the_path = the_path + "/" +tokens[x]
        #the_path = the_path[:-2]
        self.dismiss()
  
    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		     
class AddItemPopup(Popup):
    target = ""
   
    def cancel(self):
        self.dismiss()
        app = App.get_running_app()
        screen = app.root.get_screen(app.root.current)
        if screen:
            screen.closePopup()

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class AddSpeciesPopup(Popup):
    target = ""
   
    def cancel(self):
        self.dismiss()
        app = App.get_running_app()
        screen = app.root.get_screen('model_edit')
        screen.closePopup()

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class AddCustomPopup(Popup):
    target = ""

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class AddBoundaryPopup(Popup):
    target = ""
    the_boundary_id = ""
   
    def cancel(self):
        self.dismiss()
        app = App.get_running_app()
        screen = app.root.get_screen('model_edit')
        screen.closePopup()

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
class RenderImagePopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		

class RenderVideoPopup(Popup):

    def onDismiss(self, instance):
        screen = qUtility.getModelEditorScreen()
        screen.current_popup = None	
        return False
		
    	
class Draggable(Image):
	# let kivy take care of kwargs and get signals for free by using
    # properties
    droppable_zone_objects = ListProperty([])
    bound_zone_objects = ListProperty([])
    drag_opacity = NumericProperty(1.0)
    drop_func = ObjectProperty(None)
    drop_args = ListProperty([])
    remove_on_drag = BooleanProperty(True)
    
    children = []
	
    def __init__(self, **kw):
        super(Image, self).__init__(**kw)

        self.register_event_type("on_drag_start")
        self.register_event_type("on_being_dragged")
        self.register_event_type("on_drag_finish")
        self.register_event_type("on_motion_over")
        self.register_event_type("on_motion_out")

        self._dragged = False
        self._dragable = True
        self._fired_already = False

    def set_dragable(self, value):
        self._dragable = value

    def on_pos(self, *largs):
		if not self.parent:
			return
			
		if self.x < 0:
			self.x = 0
		elif self.right > self.parent.width:
			self.right = self.parent.width

		if self.y < 0:
			self.y = 0
		elif self.top > self.parent.height:
			self.top = self.parent.height
			
    def set_remove_on_drag(self, value):
        """
        This function sets the property that determines whether the dragged widget is just copied from its parent or taken from its parent
        @param value: either True or False. If True then the widget will disappear from its parent on drag, else the widget will jsut get copied for dragging
        """
        self.remove_on_drag = value

    def set_bound_axis_positions(self):
        for obj in self.bound_zone_objects:
            try:
                if self.max_y < obj.y+obj.size[1]-self.size[1]:
                    self.max_y = obj.y+obj.size[1]-self.size[1]
            except AttributeError:
                self.max_y = obj.y+obj.size[1]-self.size[1]
            try:
                if self.max_x < obj.x+obj.size[0]-self.size[0]:
                    self.max_x = obj.x + obj.size[0]-self.size[0]
            except AttributeError:
                self.max_x = obj.x+obj.size[0]-self.size[0]
            try:
                if self.min_y > obj.y:
                    self.min_y = obj.y
            except AttributeError:
                self.min_y = obj.y
            try:
                if self.min_x > obj.x:
                    self.min_x = obj.x
            except AttributeError:
                self.min_x = obj.x

    def on_touch_down(self, touch):
        if self.collide_point(touch.x, touch.y) and self._dragable:
            # detect if the touch is short - has time and end (if not dispatch drag)
            if abs(touch.time_end - touch.time_start) > 0.2:
                self.dispatch("on_drag_start")


    def on_touch_up(self, touch):
        if self._dragable and self._dragged:
            self.short_touch = True
            self.dispatch("on_drag_finish")
            self.short_touch = False

    def on_touch_move(self, touch):
        if self._dragged and self._dragable:
            x = touch.x - self.width/2
            y = touch.y - self.height/2
            old_x = x
            old_y = y
            try:
                if touch.x < self.min_x:
                    x = self.min_x
                if touch.x > self.max_x:
                    x = self.max_x
                if touch.y < self.min_y:
                    y = self.min_y
                if touch.y > self.max_y:
                    y = self.max_y
            except AttributeError:
                pass
                
            self.pos = (x, y)
            dx = x - old_x
            dy = y - old_y
            
            for child in self.children:
				pass
				child_x = child.pos[0] + dx
				child_y = child.pos[1] + dy
				child.pos = (child_x, child_y)

    def easy_access_dnd(self, function_to_do, function_to_do_out, arguments = [], bind_functions = []):
        """
        This function enables something that can be used instead of drag n drop
        @param function_to_do: function that is to be called when mouse_over event is fired on the widget
        @param bind_functions: what is really to be done - background function for GUI functionality
        """
        Window.bind(mouse_pos=self.on_motion)
        self.easy_access_dnd_function = function_to_do
        self.easy_access_dnd_function_out = function_to_do_out
        self.easy_access_dnd_function_aguments = arguments
        self.easy_access_dnd_function_binds = bind_functions

    def on_motion(self, etype, moutionevent):
        if self.collide_point(Window.mouse_pos[0], Window.mouse_pos[1]):
            if not self._fired_already:
                self.dispatch("on_motion_over")
        else:
            self.dispatch("on_motion_out")

    def on_motion_over(self):
        self.easy_access_dnd_function(
            self.easy_access_dnd_function_aguments,
            self.easy_access_dnd_function_binds)

        self._fired_already = True

    def on_motion_out(self):
        try:
            self.easy_access_dnd_function_out()
        except AttributeError:
            pass
        self._fired_already = False

    def on_drag_start(self):
        self.opacity = self.drag_opacity
        self.set_bound_axis_positions()
        self._old_drag_pos = self.pos
        self._old_parent = self.parent
        self._old_index = self.parent.children.index(self)
        self._dragged = True

    def on_drag_finish(self):
        if self._dragged and self._dragable:
            self.opacity = 1.0

            self._dragged = False

    def deparent(self, widget="dumb", anim="dumb2"):
        self.get_root_window().remove_widget(self)

    def on_being_dragged(self):
		pass

    def reborn(self, widget, anim):
        self.deparent()
        self._old_parent.add_widget(self, index=self._old_index)

    def reparent(self, widget):
        parent = widget.parent
        orig_size = widget.size
        if parent:
            parent.remove_widget(widget)
            parent.get_root_window().add_widget(widget)
            widget.size_hint = (None, None)
            widget.size = orig_size
 
class DialogBanner(Widget):
	dialog = None
	title_length = NumericProperty(1)
	
	def __init__(self, dialog, **kw):
		self.dialog = dialog
		super(DialogBanner, self).__init__(**kw)
	
		
class DraggableLabel(DragBehavior, Label):
	pass
	
class DraggableButton(DragBehavior, Button):
	pass
	
class DraggableControl(DragBehavior, GridLayout):
	pass
	           
class DraggableGridWideNoImage(DragBehavior, GridLayout):
	pass
	           
class DraggableGridWide(DragBehavior, GridLayout):
	dialog_image = StringProperty()

class DraggableGrid(DragBehavior, GridLayout):
	dialog_image = StringProperty()
	
class StaticCanvas(FloatLayout):
	pass
	
class FloatCanvas(FloatLayout):
	pass
	
class DynamicLabel(Label):
	label_position = ListProperty()
		
class DraggableCanvas(DragBehavior, GridLayout):
	def on_pos(self, *largs):
		if self.x < -qUtility.getModelEditorScreen().width:
			self.x = -qUtility.getModelEditorScreen().width
		elif self.right > qUtility.getModelEditorScreen().width*2:
			self.right = qUtility.getModelEditorScreen().width*2

		if self.y < -qUtility.getModelEditorScreen().height:
			self.y = -qUtility.getModelEditorScreen().height
		elif self.top > qUtility.getModelEditorScreen().height*2:
			self.top = qUtility.getModelEditorScreen().height*2	
			
class DisplayPanel(Widget):
	pass
	
class ModelWidget(DragBehavior, Image):
	is_selected = False
	is_grabbed = False
	target = ""
	data = None
		
	def __init__(self, **kwargs):
		self.interactions = {}
		super(ModelWidget, self).__init__(**kwargs)
		
	def on_mouse_move(self, x, y):
		if self.collide_point(x, y):
			return True
		return False
            
	def on_touch_down(self, touch):
		if not self.collide_point(touch.x, touch.y):
			return
			
		qUtility.getGraphicalEditorScreen().widget_touched = True
		
		if not self.is_selected:
			if not qUtility.getModelEditorScreen().keyboard_manager.holding_ctrl:
				self.is_selected = True
				print "SEEELECTING"
				qUtility.getGraphicalEditorScreen().selectWidget(self)
		if not qUtility.getModelEditorScreen().keyboard_manager.holding_ctrl:
			return
		
		self.is_grabbed = True
		qUtility.getGraphicalEditorScreen().grabWidget(self)
		super(ModelWidget, self).on_touch_down(touch)

	def on_touch_up(self, touch):
		if self.is_grabbed:
			qUtility.getGraphicalEditorScreen().releaseWidget(self)
		super(ModelWidget, self).on_touch_up(touch)

	def on_pos(self, *largs):
			
		screen = qUtility.getGraphicalEditorScreen()
		width = qUtility.getGraphicalEditorScreen().splitter.width
		height = qUtility.getGraphicalEditorScreen().height
		
		if not screen:
			return
		if self.x < 0:
			self.x = 0
		elif self.right > width:
			self.right = width

		if self.y < 0:
			self.y = 0
		elif self.top > height:
			self.top = height
			
		print "\t\tTHE TARGET : " + self.target
		if len(self.interactions) > 0:
			self.updateInteractionLines()
		
	def updateInteractionLines(self):
		for (line, role) in self.interactions.iteritems():
			pos = line.the_position
			new_pos = pos
			if role == "A":
				new_pos[0] = self.x+(self.width/2)
				new_pos[1] = self.y+(self.height/2)
			if role == "B":
				new_pos[2] = self.x+(self.width/2)
				new_pos[3] = self.y+(self.height/2)
				
			qUtility.getGraphicalEditorScreen().removeLine(line)
			
			new_line = InteractionLine()
			new_line.pos_hint_x = None
			new_line.pos_hint_y = None
			new_line.data = line.data
			new_line.target = line.target
			new_line.partner_a = line.partner_a
			new_line.partner_b = line.partner_b
			
			x1 = line.partner_a.x + (line.partner_a.width/2)
			y1 = line.partner_a.y + (line.partner_a.height/2)
			x2 = line.partner_b.x + (line.partner_b.width/2)
			y2 = line.partner_b.y + (line.partner_b.height/2)
					
			new_line.partner_a.addInteractionAsA(new_line, line)
			new_line.partner_b.addInteractionAsB(new_line, line)
					
			new_line.the_position = [x1, y1, x2, y2]
					
			qUtility.getGraphicalEditorScreen().addModelWidget(new_line)
			
			#with line.canvas:
			#	line.canvas.clear()
			#	Color(0, 0, 0, 1)
			#	Line(points=new_pos, width=1, joint="bevel")
			
	def addInteractionAsA(self, line, old=None):
		if old:
			if old in self.interactions.keys():
				del self.interactions[old]
		self.interactions[line] = "A"
	
	def addInteractionAsB(self, line, old=None):
		if old:
			if old in self.interactions.keys():
				del self.interactions[old]
		self.interactions[line] = "B"
			
class InteractionLine(Widget):
	is_selected = False
	is_grabbed = False
	target = ""
	data = None
	partner_a = None
	partner_b = None
	the_position = ListProperty()
	
	#def on_touch_down(self, touch):
	#	if not self.collide_point(touch.x, touch.y):
	#		return
			
	#	qUtility.getGraphicalEditorScreen().widget_touched = True
		
	#	if not self.is_selected:
	#		if not qUtility.getModelEditorScreen().keyboard_manager.holding_ctrl:
	#			self.is_selected = True
	#			print "SEEELECTING INTERACTION"
	#			qUtility.getGraphicalEditorScreen().selectWidget(self)
	#	if not qUtility.getModelEditorScreen().keyboard_manager.holding_ctrl:
	#		return
		
	#	super(InteractionLine, self).on_touch_down(touch)

	
class DraggableImage(DragBehavior, Image):
	def on_pos(self, *largs):
		if not self.parent:
			return
			
		if self.x < 0:
			self.x = 0
		elif self.right > self.parent.width:
			self.right = self.parent.width

		if self.y < 0:
			self.y = 0
		elif self.top > self.parent.height:
			self.top = self.parent.height
 
class SearchBox(DragBehavior, GridLayout):
	def on_pos(self, *largs):
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		if not self.parent:
			return
			
		if self.x < 0:
			self.x = 0
		elif self.right > screen.width:
			self.right = screen.width

		if self.y < 0:
			self.y = 0
		elif self.top > screen.height:
			self.top = screen.height
			   	
class DialogBox(Draggable):
	
	droppable_zone_objects = ListProperty([])
	bound_zone_objects = ListProperty([])
	drag_opacity = NumericProperty(1.0)
	drop_func = ObjectProperty(None)
	drop_args = ListProperty([])
	remove_on_drag = BooleanProperty(True)
    
	def __init__(self, **kw):
		super(Draggable, self).__init__(**kw)
		self.register_event_type("on_drag_start")
		self.register_event_type("on_being_dragged")
		self.register_event_type("on_drag_finish")
		self.register_event_type("on_motion_over")
		self.register_event_type("on_motion_out")

		self._dragged = False
		self._dragable = True
		self._fired_already = False
		
class Tooltip(Label):
    pass

