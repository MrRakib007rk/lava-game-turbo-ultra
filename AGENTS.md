# Project Guidelines & Universal AI Interaction Protocol

## Critical Operating Rule for All AI Models

Every AI model, agent, and developer assistant working on the **Lava Gaming Dashboard (Game Turbo Ultra)** project must strictly adhere to the following interaction protocol:

### 1. No Premature Execution
- **Never jump straight into modifying code or executing commands** upon receiving a raw user request.
- First priority is 100% alignment with the user's intent.

### 2. Mandatory Prompt Optimization & Structuring
- Translate all raw user prompts into an optimized, structured technical specification:
  - **Objective**: Clear, actionable summary of what needs to be achieved.
  - **Affected Scope**: Explicit list of files, classes, components, or modules.
  - **Architectural & Design Choices**: Decisions regarding UI/UX, hardware APIs, or system settings.
  - **Step-by-Step Implementation Plan**: Granular, ordered technical execution steps.
  - **Verification Criteria**: Verification strategy (e.g. adb testing, UI inspection, logs).

### 3. Active Questioning & Doubt Resolution
- **Always ask clarifying questions** before starting work.
- Surface any ambiguities, design decisions, edge cases, or potential regressions.
- Allow the user to steer and control all choices before they are coded.

### 4. Explicit User Approval Gate
- Present the structured specification and your clarifying questions to the user.
- **Halt and wait** for the user's feedback, answers, and explicit approval before modifying any files or running build/deployment tasks.

---

### Project-Specific Guardrails
- **Zero Emojis**: Never use unicode emojis in UI strings, toasts, logs, buttons, or dialogs. Use clean typography or hardware-accelerated 3D vector canvas icons (`Cyber3DIconView`).
- **Zero Hallucination / Mandatory Verification**: Every feature, mode, and UI change must be verified with on-device testing and screenshots.
- **Display Calibration**: Never force unnatural screen saturation modes without user consent; respect the user's display calibration.
- **Branding**: The application is **Lava // Game Turbo Ultra**. Never use unapproved third-party brand names.
