# Project Guidelines

Follow these guidelines whenever you create or edit files in the project root or any of its modules.

## KISS — Keep Solutions Simple

- Choose the simplest clear solution that fully addresses the current task.
- Add layers, dependencies, general-purpose classes, and settings only when there is a specific need.
- Match the model's complexity and the number of classes and files to the complexity of the task.

## DRY — Search and Reuse

- Before creating a class, function, view, state model, or other element, search the entire project for an existing element that serves a similar purpose. Start with `rg` and `rg --files`.
- If a suitable element already exists, reuse it or adapt it for shared use instead of copying it.
- If the same logic appears in several places, consider extracting it into a shared function, class, or view. Reuse the extracted element in all affected places.
- Combine elements that follow the same behavior rules. Visual similarity alone does not justify a complex general-purpose component with multiple switches.

## Shared Logic Across Modules

- When several modules need the same logic, choose a separate shared module that all consumers can depend on without violating the project's architecture.
- Look for a suitable existing shared module first. Create one only when there is no suitable module and actual reuse justifies the extraction.
- Before deciding where shared logic belongs, check each module's purpose and actual dependencies in `build.gradle`, `build.gradle.kts`, and `settings.gradle`. Judge whether a dependency is appropriate using more than the module name.
- Avoid circular dependencies. Keep the shared module independent of the modules that use it.
- Preserve layer boundaries. The `domain` layer must stay independent of `presentation` and concrete `data` implementations. The `data` layer must stay independent of `presentation`.
- Place shared views in a suitable shared UI module. Keep UI dependencies out of domain logic modules.
- Keep independent screen modules separate. Place components they both use in a shared module that both can access.
- Pass the required data and action handlers to the shared module. Keep it independent of each consuming module's internal ViewModels, screens, and storage.

## Comments and Change Explanations

- Add explanatory code comments in English when changing logic. When behavior changes, update existing comments so they stay accurate.
- Explain why the changed code is needed, how it works, and which conditions it handles. Use plain language and keep specialized terminology to a minimum.
- Explain the intent behind the change. Focus comments on the reasoning a reader needs to understand the solution.
- For file formats that do not support comments, preserve the file format. Explain the change in related code where appropriate and in the response to the user.
- In the final response, briefly explain in English  what changed, why it changed, and how you verified the result. If you extract shared logic, say what is reused and why you chose that module.

## File and Folder Organization

- Give each file one main purpose, such as a screen, standalone view, class, state model, or group of small, closely related functions.
- Put independent views, classes, and functions in separate, clearly named files.
- Keep standalone and reusable components outside the screen file. Small private implementation details may stay with the main declaration if the file remains compact and readable.
- Group files by purpose in folders such as `screens`, `components`, `state`, and `viewmodels`, following the module's existing structure.
- When editing a large file, extract the independent parts affected by the change to keep the file from growing further. Limit the split to the current task.
- Decide where to split files based on how the code fits together. Keep those relationships clear and follow KISS.

## Sensitive Data and `DisposableEffect`

- Preserve the user's on-screen data when they close the app screen, rotate the device, or change the theme.

## Adding Files

- Stage each file you add to the project in Git. Do not create commits yourself.

## Visual Style

- Follow Material Design 3. Keep UI elements tidy and pay attention to text alignment.

## Code Style

- Use named constants or enums for magic strings and numbers.

## Coroutine dispatchers injection 

- Inject coroutine dispatchers instead of simply using Dispatchers.IO or Dispatchers.Main
